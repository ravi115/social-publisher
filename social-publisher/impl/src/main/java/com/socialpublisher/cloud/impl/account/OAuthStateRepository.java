package com.socialpublisher.cloud.impl.account;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface OAuthStateRepository extends JpaRepository<OAuthStateEntity, String> {
    @Transactional
    @Modifying
    @Query("delete from OAuthStateEntity s where s.expiresAt < :now")
    void deleteExpired(Instant now);

    /** Returns 1 only for the first caller with a live state, which makes it single use. */
    @Transactional
    @Modifying
    @Query("delete from OAuthStateEntity s where s.state = :state and s.platform = :platform and s.expiresAt >= :now")
    int consume(String state, String platform, Instant now);
}
