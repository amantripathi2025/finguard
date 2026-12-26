package dev.finguard.account;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accounts;

    public AccountController(AccountService accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(Authentication auth) {
        return accounts.createWallet(UUID.fromString(auth.getName()));
    }

    @GetMapping
    public List<AccountResponse> myAccounts(Authentication auth) {
        return accounts.findByOwner(UUID.fromString(auth.getName()));
    }
}
