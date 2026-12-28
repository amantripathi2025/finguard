package dev.finguard.ledger;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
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
}
