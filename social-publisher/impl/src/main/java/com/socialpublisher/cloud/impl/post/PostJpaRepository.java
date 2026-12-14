package com.socialpublisher.cloud.impl.post;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface PostJpaRepository extends JpaRepository<PostEntity, UUID> {
    Optional<PostEntity> findByIdempotencyKey(String idempotencyKey);

    List<PostEntity> findTop100ByOrderByCreatedAtDesc();

    @Transactional
    @Modifying
    @Query("update PostEntity p set p.status = :status, p.externalId = :externalId, p.error = :error, p.updatedAt = :now where p.id = :id")
    void finish(UUID id, String status, String externalId, String error, Instant now);

    @Transactional
    @Modifying
    @Query("update PostEntity p set p.status = 'UNKNOWN', p.updatedAt = :now where p.status = 'PUBLISHING'")
    int markInterrupted(Instant now);

    @Transactional
    @Modifying
    @Query("delete from PostEntity p where p.accountId = :accountId")
    void deleteByAccount(UUID accountId);
}
