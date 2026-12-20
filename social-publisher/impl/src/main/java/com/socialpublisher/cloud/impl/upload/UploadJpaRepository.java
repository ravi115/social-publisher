package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface UploadJpaRepository extends JpaRepository<UploadEntity, UploadKey> {

    @Query("select u from UploadEntity u where u.status not in :done and u.nextRunAt <= :now "
            + "and (u.claimedUntil is null or u.claimedUntil < :now) order by u.nextRunAt")
    List<UploadEntity> findDue(@Param("now") Instant now, @Param("done") Collection<UploadStatus> done,
                               Pageable page);

    /**
     * Locks the account's unfinished rows, in key order, until the transaction ends: two replicas claiming rows of
     * one account take turns, so the second sees the first one's hold.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UploadEntity u where u.key.accountId = :account and u.status not in :done order by u.key.id")
    List<UploadEntity> lockActive(@Param("account") UUID account, @Param("done") Collection<UploadStatus> done);

    /** The one conditional update that decides which replica runs a step. 1 for the winner, 0 for the others. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update UploadEntity u set u.claimedUntil = :until where u.key.accountId = :account and u.key.id = :id "
            + "and (u.claimedUntil is null or u.claimedUntil < :now)")
    int claim(@Param("account") UUID account, @Param("id") UUID id, @Param("now") Instant now,
              @Param("until") Instant until);

    /** The running step asks for more time. Only the holder's own hold is extended. */
    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("update UploadEntity u set u.claimedUntil = :until where u.key.accountId = :account and u.key.id = :id "
            + "and u.claimedUntil is not null and u.claimedUntil >= :now")
    int extend(@Param("account") UUID account, @Param("id") UUID id, @Param("now") Instant now,
               @Param("until") Instant until);

    boolean existsByKey_AccountIdAndStatusNotIn(UUID accountId, Collection<UploadStatus> done);

    @Transactional
    long deleteByKey_AccountId(UUID accountId);

    @Query("select u from UploadEntity u where u.key.accountId = :account "
            + "and (:status is null or u.status = :status) and (:platform is null or u.platform = :platform) "
            + "and (:type is null or u.postType = :type)")
    Page<UploadEntity> search(@Param("account") UUID account, @Param("status") UploadStatus status,
                              @Param("platform") PlatformType platform, @Param("type") PostType type,
                              Pageable page);
}
