package dev.finguard.account;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(UUID id, String type, String currency, String status, BigDecimal balance) {

    public static AccountResponse from(Account a, BigDecimal balance) {
        return new AccountResponse(a.getId(), a.getType(), a.getCurrency(), a.getStatus(), balance);
    }
}
