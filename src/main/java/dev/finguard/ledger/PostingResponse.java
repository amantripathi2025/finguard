package dev.finguard.ledger;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PostingResponse(
        UUID id,
        UUID journalEntryId,
        BigDecimal amount,
        OffsetDateTime createdAt
) {
    public static PostingResponse from(Posting p) {
        return new PostingResponse(p.getId(), p.getJournalEntryId(), p.getAmount(), p.getCreatedAt());

    }
}
