package dev.finguard.ledger;

import dev.finguard.account.Account;
import dev.finguard.account.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Saara paisa yahin se move hota hai.
 * Har operation ek journal entry + postings likhta hai jinka jod zero hota hai.
 */
@Service
public class LedgerService {

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;
    private final PostingRepository postings;
    private final IdempotencyStore idem;

    public LedgerService(AccountRepository accounts,
                         JournalEntryRepository entries,
                         PostingRepository postings,
                         IdempotencyStore idem) {
        this.accounts = accounts;
        this.entries = entries;
        this.postings = postings;
        this.idem = idem;
    }

    /**
     * Wallet me paisa daalna.
     * Do postings: SYSTEM_CASH_IN se -amount, wallet me +amount. Jod = 0.
     */
    @Transactional
    public UUID deposit(UUID walletId, UUID ownerId, BigDecimal amount) {
        // wallet dhoondho
        Account wallet = accounts.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));

        // wallet tumhara hi hona chahiye
        if (!ownerId.equals(wallet.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        // system account jahan se paisa aata hai
        Account cashIn = accounts.findFirstByType("SYSTEM_CASH_IN")
                .orElseThrow(() -> new IllegalStateException("system account missing"));

        // ek journal entry = ek event
        JournalEntry entry = entries.save(new JournalEntry("DEPOSIT", null));

        // do postings, jinka jod zero
        postings.save(new Posting(entry.getId(), cashIn.getId(), amount.negate()));
        postings.save(new Posting(entry.getId(), wallet.getId(), amount));

        return entry.getId();
    }

    /**
     * Ek wallet se doosre me paisa bhejna.
     * Idempotent: wahi Idempotency-Key dobara aayi to wahi journal entry wapas,
     * paisa ek hi baar katega.
     */
    @Transactional
    public UUID transfer(TransferRequest req, UUID ownerId, String idempotencyKey) {
        // request ka fingerprint: same key par alag request aayi to pakdi jayegi
        String fingerprint = req.fromAccountId() + ":" + req.toAccountId() + ":"
                + req.amount().stripTrailingZeros().toPlainString();

        // key "claim" karo: INSERT ... ON CONFLICT DO NOTHING
        // true = hum pehle hain, kaam karna hai
        boolean claimed = idem.claim(ownerId, idempotencyKey, fingerprint);

        if (!claimed) {
            // key pehle se hai -> purani row padho
            IdempotencyStore.Row row = idem.find(ownerId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("idempotency state missing"));

            // same key, alag body -> reject
            if (!row.fingerprint().equals(fingerprint)) {
                throw new IllegalArgumentException("idempotency key reused with a different request");
            }
            // abhi chal raha hai -> baad me retry karo
            if (!"COMPLETED".equals(row.status())) {
                throw new IllegalStateException("request in progress");
            }
            // pehle ho chuka -> wahi jawab wapas
            return row.journalEntryId();
        }

        // apne hi account me transfer nahi
        if (req.fromAccountId().equals(req.toAccountId())) {
            throw new IllegalArgumentException("same account");
        }

        // dono accounts id order me lock karo (FOR UPDATE) - deadlock se bachne ke liye
        List<Account> locked = accounts.lockByIds(List.of(req.fromAccountId(), req.toAccountId()));
        if (locked.size() != 2) {
            throw new IllegalArgumentException("account not found");
        }

        Account from = locked.stream()
                .filter(a -> a.getId().equals(req.fromAccountId()))
                .findFirst()
                .orElseThrow();

        // bhejne wala account tumhara hi ho
        if (!ownerId.equals(from.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        // balance = postings ka jod
        BigDecimal balance = postings.balanceOf(from.getId());
        if (balance.compareTo(req.amount()) < 0) {
            throw new IllegalArgumentException("insufficient funds");
        }

        // entry pehle DB me bhejo (saveAndFlush) - warna idempotency ka FK fail hoga
        JournalEntry entry = entries.saveAndFlush(new JournalEntry("TRANSFER", null));

        // do postings: bhejne wale se -, paane wale me +
        postings.save(new Posting(entry.getId(), from.getId(), req.amount().negate()));
        postings.save(new Posting(entry.getId(), req.toAccountId(), req.amount()));

        // key ko COMPLETED mark karo, journal entry id ke saath
        idem.complete(ownerId, idempotencyKey, entry.getId());

        return entry.getId();
    }

    /**
     * Ek account ke postings ka ek page, naye se purane.
     * Keyset pagination: cursor = pichhle page ki aakhri row ki id.
     */
    @Transactional(readOnly = true)
    public PageResponse history(UUID accountId, UUID ownerId, UUID cursor, int limit) {
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));

        // sirf apna account dekh sakte ho
        if (!ownerId.equals(account.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        // ek extra row maango - pata chalega ki aur rows hain ya nahi
        int fetch = limit + 1;
        List<Posting> rows = (cursor == null)
                ? postings.firstPage(accountId, fetch)          // pehla page
                : postings.pageAfter(accountId, cursor, fetch);  // cursor ke baad wala page

        boolean hasMore = rows.size() > limit;
        List<Posting> page = hasMore ? rows.subList(0, limit) : rows;

        // agli page ka cursor = is page ki aakhri row ki id
        String next = hasMore ? page.get(page.size() - 1).getId().toString() : null;

        return new PageResponse(page.stream().map(PostingResponse::from).toList(), next);
    }
    /**
     * Ek account ka statement ek period ke liye.
     * opening = period se pehle ka balance, closing = opening + period ke postings.
     */
    @Transactional(readOnly = true)
    public StatementResponse statement(UUID accountId, UUID ownerId,
                                       OffsetDateTime from, OffsetDateTime to) {
        // account dhoondho + ownership check
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));

        if (!ownerId.equals(account.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        // period se pehle ka balance
        BigDecimal opening = postings.balanceBefore(accountId, from);

        // period ke andar ke postings
        List<Posting> rows = postings.inRange(accountId, from, to);

        // closing = opening + in postings ka jod
        BigDecimal closing = opening.add(
                rows.stream().map(Posting::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));

        return new StatementResponse(
                accountId, from, to, opening, closing,
                rows.stream().map(PostingResponse::from).toList());
    }

}
