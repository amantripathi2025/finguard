package dev.finguard.account;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional
    public AccountResponse createWallet(UUID userId) {
        Account account = new Account(userId, "USER_WALLET", "INR");
        accounts.save(account);
        return AccountResponse.from(account);
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> findByOwner(UUID userId) {
        return accounts.findByUserId(userId).stream().map(AccountResponse::from).toList();
    }
}
