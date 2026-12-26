package dev.finguard.ledger;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntry {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String status;

    private String reference;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    protected JournalEntry() {
    }

    public JournalEntry(String type, String reference) {
        this.id = UUID.randomUUID();
        this.type = type;
        this.status = "POSTED";
        this.reference = reference;
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public String getType() { return type; }
    public String getStatus() { return status; }
    public String getReference() { return reference; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
