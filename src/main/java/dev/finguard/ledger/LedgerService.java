package dev.finguard.ledger;

import dev.finguard.account.Account;
import dev.finguard.account.AccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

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

    @Transactional
    public UUID deposit(UUID walletId, UUID ownerId, BigDecimal amount) {
        Account wallet = accounts.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));

        if (!ownerId.equals(wallet.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        Account cashIn = accounts.findFirstByType("SYSTEM_CASH_IN")
                .orElseThrow(() -> new IllegalStateException("system account missing"));

        JournalEntry entry = entries.save(new JournalEntry("DEPOSIT", null));

        postings.save(new Posting(entry.getId(), cashIn.getId(), amount.negate()));
        postings.save(new Posting(entry.getId(), wallet.getId(), amount));

        return entry.getId();
    }

    @Transactional
    public UUID transfer(TransferRequest req, UUID ownerId, String idempotencyKey) {
        String fingerprint = req.fromAccountId() + ":" + req.toAccountId() + ":"
                + req.amount().stripTrailingZeros().toPlainString();

        boolean claimed = idem.claim(ownerId, idempotencyKey, fingerprint);

        if (!claimed) {
            IdempotencyStore.Row row = idem.find(ownerId, idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("idempotency state missing"));

            if (!row.fingerprint().equals(fingerprint)) {
                throw new IllegalArgumentException("idempotency key reused with a different request");
            }
            if (!"COMPLETED".equals(row.status())) {
                throw new IllegalStateException("request in progress");
            }
            return row.journalEntryId();
        }

        if (req.fromAccountId().equals(req.toAccountId())) {
            throw new IllegalArgumentException("same account");
        }

        List<Account> locked = accounts.lockByIds(List.of(req.fromAccountId(), req.toAccountId()));
        if (locked.size() != 2) {
            throw new IllegalArgumentException("account not found");
        }

        Account from = locked.stream()
                .filter(a -> a.getId().equals(req.fromAccountId()))
                .findFirst()
                .orElseThrow();

        if (!ownerId.equals(from.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        BigDecimal balance = postings.balanceOf(from.getId());
        if (balance.compareTo(req.amount()) < 0) {
            throw new IllegalArgumentException("insufficient funds");
        }

        JournalEntry entry = entries.saveAndFlush(new JournalEntry("TRANSFER", null));

        postings.save(new Posting(entry.getId(), from.getId(), req.amount().negate()));
        postings.save(new Posting(entry.getId(), req.toAccountId(), req.amount()));

        idem.complete(ownerId, idempotencyKey, entry.getId());

        return entry.getId();
    }

    @Transactional(readOnly = true)
    public List<PostingResponse> history(UUID accountId, UUID ownerId) {
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));

        if (!ownerId.equals(account.getUserId())) {
            throw new IllegalArgumentException("not your account");
        }

        return postings.findByAccountIdOrderByCreatedAtDesc(accountId)
                .stream()
                .map(PostingResponse::from)
                .toList();
    }
}
