package dev.finguard.ledger;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Ek account ka statement ek period ke liye.
 * openingBalance = period se pehle ka balance
 * closingBalance = opening + is period ke saare postings
 */
public record StatementResponse(
        UUID accountId,
        OffsetDateTime from,
        OffsetDateTime to,
        BigDecimal openingBalance,
        BigDecimal closingBalance,
        List<PostingResponse> transactions
) {}
