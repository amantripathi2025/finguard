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

    public LedgerService(AccountRepository accounts,
                         JournalEntryRepository entries,
                         PostingRepository postings) {
        this.accounts = accounts;
        this.entries = entries;
        this.postings = postings;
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
    public UUID transfer(TransferRequest req, UUID ownerId) {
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

        JournalEntry entry = entries.save(new JournalEntry("TRANSFER", null));

        postings.save(new Posting(entry.getId(), from.getId(), req.amount().negate()));
        postings.save(new Posting(entry.getId(), req.toAccountId(), req.amount()));

        return entry.getId();
    }
}
