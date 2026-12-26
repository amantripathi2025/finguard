package dev.finguard.account;

import java.util.UUID;

public record AccountResponse(UUID id, String type, String currency, String status) {

    public static AccountResponse from(Account a) {
        return new AccountResponse(a.getId(), a.getType(), a.getCurrency(), a.getStatus());
    }
}
