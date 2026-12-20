package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadError;
import com.socialpublisher.cloud.api.upload.UploadFilter;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class UploadRepositoryImpl implements UploadRepository {
    private static final Set<UploadStatus> DONE = Set.of(UploadStatus.PUBLISHED, UploadStatus.FAILED);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final UploadJpaRepository jpa;
    private final TransactionTemplate tx;

    public UploadRepositoryImpl(UploadJpaRepository jpa, PlatformTransactionManager transactions) {
        this.jpa = jpa;
        this.tx = new TransactionTemplate(transactions);
    }

    @Override
    @Transactional
    public Upload save(Upload upload) {
        UploadEntity e = jpa.findById(new UploadKey(upload.accountId(), upload.id())).orElseGet(UploadEntity::new);
        e.key = new UploadKey(upload.accountId(), upload.id());
        e.platform = upload.platform();
        e.postType = upload.postType();
        e.request = upload.request().toString();
        e.status = upload.status();
        e.error = upload.error() == null ? null : upload.error().toJson();
        e.attempts = upload.attempts();
        e.nextRunAt = micros(upload.nextRunAt());
        e.claimedUntil = micros(upload.claimedUntil());
        e.createdAt = micros(upload.createdAt());
        e.updatedAt = micros(upload.updatedAt());
        return toDomain(jpa.saveAndFlush(e));
    }

    @Override
    public Optional<Upload> find(UUID accountId, UUID uploadId) {
        return jpa.findById(new UploadKey(accountId, uploadId)).map(UploadRepositoryImpl::toDomain);
    }

    @Override
    public List<Upload> claimDue(int limit, Instant now, Duration lease) {
        if (limit <= 0) {
            return List.of();
        }
        List<Upload> won = new ArrayList<>();
        Set<UUID> accounts = new java.util.HashSet<>();
        // Look at more rows than we need: some belong to an account that already has a step running.
        for (UploadEntity e : jpa.findDue(now, DONE, PageRequest.of(0, limit * 4))) {
            if (won.size() >= limit) {
                break;
            }
            UUID account = e.key.accountId();
            if (accounts.contains(account)) {
                continue;
            }
            if (claim(account, e.key.id(), now, lease)) {
                accounts.add(account);
                jpa.findById(e.key).ifPresent(fresh -> won.add(toDomain(fresh)));
            }
        }
        return won;
    }

    /**
     * Claims one row if no other row of its account is held. The account's rows are locked while this is decided,
     * so two replicas going for two rows of one account cannot both win.
     */
    boolean claim(UUID account, UUID id, Instant now, Duration lease) {
        Boolean won = tx.execute(status -> {
            for (UploadEntity row : jpa.lockActive(account, DONE)) {
                if (row.claimedUntil != null && row.claimedUntil.isAfter(now)) {
                    return false;
                }
            }
            return jpa.claim(account, id, now, now.plus(lease).truncatedTo(ChronoUnit.MICROS)) == 1;
        });
        return Boolean.TRUE.equals(won);
    }

    @Override
    public boolean extend(UploadKey key, Instant now, Duration lease) {
        return jpa.extend(key.accountId(), key.id(), now, now.plus(lease).truncatedTo(ChronoUnit.MICROS)) == 1;
    }

    @Override
    @Transactional
    public void update(UploadKey key, UploadChange change) {
        UploadEntity e = jpa.findById(key).orElseThrow();
        e.status = change.status();
        e.attempts = change.attempts();
        e.nextRunAt = micros(change.nextRunAt());
        e.error = change.error() == null ? null : change.error().toJson();
        e.claimedUntil = null;
        e.updatedAt = micros(Instant.now());
        jpa.saveAndFlush(e);
    }

    @Override
    public boolean hasActive(UUID accountId) {
        return jpa.existsByKey_AccountIdAndStatusNotIn(accountId, DONE);
    }

    @Override
    public void deleteByAccount(UUID accountId) {
        jpa.deleteByKey_AccountId(accountId);
    }

    @Override
    public Page list(UUID accountId, UploadFilter filter, int page, int size) {
        var result = jpa.search(accountId, filter.status(), filter.platform(), filter.postType(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
        return new Page(result.getContent().stream().map(UploadRepositoryImpl::toDomain).toList(),
                result.getTotalElements());
    }

    private static Instant micros(Instant t) {
        return t == null ? null : t.truncatedTo(ChronoUnit.MICROS);
    }

    private static Upload toDomain(UploadEntity e) {
        UploadError error = e.error == null ? null : UploadError.fromJson(e.error);
        return new Upload(e.key.accountId(), e.key.id(), e.platform, e.postType, JSON.readTree(e.request), e.status,
                error, e.attempts, e.nextRunAt, e.claimedUntil, e.createdAt, e.updatedAt);
    }
}
