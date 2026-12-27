package dev.finguard.ledger;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class IdempotencyStore {

    private final JdbcTemplate jdbc;

    public IdempotencyStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean claim(UUID userId, String key, String fingerprint) {
        int rows = jdbc.update("""
                INSERT INTO idempotency_keys (user_id, key, request_fingerprint, status)
                VALUES (?, ?, ?, 'IN_PROGRESS')
                ON CONFLICT (user_id, key) DO NOTHING
                """, userId, key, fingerprint);
        return rows == 1;
    }

    public Optional<Row> find(UUID userId, String key) {
        List<Row> rows = jdbc.query(
                "SELECT request_fingerprint, status, journal_entry_id FROM idempotency_keys WHERE user_id = ? AND key = ?",
                (rs, i) -> new Row(
                        rs.getString("request_fingerprint"),
                        rs.getString("status"),
                        rs.getObject("journal_entry_id", UUID.class)),
                userId, key);
        return rows.stream().findFirst();
    }

    public void complete(UUID userId, String key, UUID journalEntryId) {
        jdbc.update("""
                UPDATE idempotency_keys
                SET status = 'COMPLETED', response_status = 201, journal_entry_id = ?
                WHERE user_id = ? AND key = ?
                """, journalEntryId, userId, key);
    }

    public record Row(String fingerprint, String status, UUID journalEntryId) {}
}
