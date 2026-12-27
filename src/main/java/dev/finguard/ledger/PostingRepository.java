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
    List<Posting> findByAccountIdOrderByCreatedAtDesc(UUID accountId);

}
