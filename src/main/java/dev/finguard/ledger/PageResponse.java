package dev.finguard.ledger;

import java.util.List;

public record PageResponse(List<PostingResponse> items, String nextCursor) {}
