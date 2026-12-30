package dev.finguard.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface PostingRepository extends JpaRepository<Posting, UUID> {

    @Query("select coalesce(sum(p.amount), 0) from Posting p where p.accountId = :accountId")
    BigDecimal balanceOf(@Param("accountId") UUID accountId);

    @Query(value = """
            SELECT * FROM postings
            WHERE account_id = :accountId
            ORDER BY created_at DESC, id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Posting> firstPage(@Param("accountId") UUID accountId, @Param("limit") int limit);

    @Query(value = """
            SELECT p.* FROM postings p
            WHERE p.account_id = :accountId
              AND (p.created_at, p.id) < (
                    SELECT c.created_at, c.id FROM postings c WHERE c.id = :cursorId)
            ORDER BY p.created_at DESC, p.id DESC
            LIMIT :limit
            """, nativeQuery = true)
    List<Posting> pageAfter(@Param("accountId") UUID accountId,
                            @Param("cursorId") UUID cursorId,
                            @Param("limit") int limit);

    /** Balance just before `at` — sab postings jinka created_at < at */
    @Query(value = """
        SELECT coalesce(sum(amount), 0) FROM postings
        WHERE account_id = :accountId AND created_at < :at
        """, nativeQuery = true)
    BigDecimal balanceBefore(@Param("accountId") UUID accountId, @Param("at") OffsetDateTime at);

    /** Statement period ke andar ke postings — [from, to) */
    @Query(value = """
        SELECT * FROM postings
        WHERE account_id = :accountId
          AND created_at >= :from AND created_at < :to
        ORDER BY created_at, id
        """, nativeQuery = true)
    List<Posting> inRange(@Param("accountId") UUID accountId,
                          @Param("from") OffsetDateTime from,
                          @Param("to") OffsetDateTime to);

    /** Un journal entries jinke postings ka jod zero nahi hai — 0 rows aana chahiye */
    @Query(value = """
        SELECT je.id FROM journal_entries je
        JOIN postings p ON p.journal_entry_id = je.id
        GROUP BY je.id
        HAVING SUM(p.amount) <> 0
        """, nativeQuery = true)
    List<UUID> findUnbalancedEntries();


}
