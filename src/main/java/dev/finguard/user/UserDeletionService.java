package dev.finguard.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserDeletionService {

    private final JdbcTemplate jdbc;

    public UserDeletionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * User ko permanently delete karta hai.
     * Order matter karta hai (FK constraints):
     *   1. uske idempotency keys
     *   2. uske accounts ke postings
     *   3. wo journal entries jo khaali ho gayi (koi posting nahi bachi)
     *   4. uske accounts
     *   5. user
     */
    @Transactional
    public void deleteUser(UUID userId) {
        jdbc.update("DELETE FROM idempotency_keys WHERE user_id = ?", userId);

        jdbc.update("""
                DELETE FROM postings
                WHERE account_id IN (SELECT id FROM accounts WHERE user_id = ?)
                """, userId);

        jdbc.update("""
                DELETE FROM journal_entries je
                WHERE NOT EXISTS (SELECT 1 FROM postings p WHERE p.journal_entry_id = je.id)
                """);

        jdbc.update("DELETE FROM accounts WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM users WHERE id = ?", userId);
    }
}
