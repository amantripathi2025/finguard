package dev.finguard.account;

import dev.finguard.ledger.DepositRequest;
import dev.finguard.ledger.LedgerService;
import dev.finguard.ledger.PageResponse;
import dev.finguard.ledger.PostingResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accounts;
    private final LedgerService ledger;

    public AccountController(AccountService accounts, LedgerService ledger) {
        this.accounts = accounts;
        this.ledger = ledger;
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

    @PostMapping("/{id}/deposit")
    public UUID deposit(@PathVariable UUID id,
                        @Valid @RequestBody DepositRequest req,
                        Authentication auth) {
        return ledger.deposit(id, UUID.fromString(auth.getName()), req.amount());
    }

    @GetMapping("/{id}/transactions")
    public PageResponse transactions(@PathVariable UUID id,
                                     @RequestParam(required = false) UUID cursor,
                                     @RequestParam(defaultValue = "20") int limit,
                                     Authentication auth) {
        return ledger.history(id, UUID.fromString(auth.getName()), cursor, limit);
    }
}
