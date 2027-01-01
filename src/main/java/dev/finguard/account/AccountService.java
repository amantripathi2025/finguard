package dev.finguard.account;

import dev.finguard.ledger.PostingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final PostingRepository postings;

    public AccountService(AccountRepository accounts, PostingRepository postings) {
        this.accounts = accounts;
        this.postings = postings;
    }

    @Transactional
    public AccountResponse createWallet(UUID userId) {
        Account account = new Account(userId, "USER_WALLET", "INR");
        accounts.save(account);
        return AccountResponse.from(account, BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> findByOwner(UUID userId) {
        // har wallet ka balance = uske postings ka jod
        return accounts.findByUserId(userId).stream()
                .map(a -> AccountResponse.from(a, postings.balanceOf(a.getId())))
                .toList();
    }
}
