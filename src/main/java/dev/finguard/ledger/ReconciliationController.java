package dev.finguard.ledger;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class ReconciliationController {

    private final PostingRepository postings;

    public ReconciliationController(PostingRepository postings) {
        this.postings = postings;
    }

    /** Ledger health check: wo journal entries jinke postings ka jod zero nahi */
    @GetMapping("/reconcile")
    public List<UUID> reconcile() {
        return postings.findUnbalancedEntries();
    }
}
