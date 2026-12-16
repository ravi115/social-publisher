package com.socialpublisher.cloud.impl.signin;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface OAuthStateRepository extends JpaRepository<OAuthStateEntity, String> {
    /** Returns 1 for the one caller that used up the state, so it can be used only once. */
    @Transactional
    @Modifying
    @Query("delete from OAuthStateEntity s where s.state = :state")
    int deleteByState(@Param("state") String state);

    @Transactional
    @Modifying
    @Query("delete from OAuthStateEntity s where s.platform.id = :platformId")
    void deleteByPlatformId(@Param("platformId") UUID platformId);

    @Transactional
    @Modifying
    @Query("delete from OAuthStateEntity s where s.expiresAt < :time")
    void deleteExpired(@Param("time") Instant time);
}
