package com.socialpublisher.cloud.impl.youtube;

import com.socialpublisher.cloud.api.youtube.YouTubeUploadData;
import com.socialpublisher.cloud.impl.upload.PlatformUploadRepository;
import com.socialpublisher.cloud.impl.upload.UploadEntity;
import com.socialpublisher.cloud.impl.upload.UploadKey;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class YouTubeUploadRepository implements PlatformUploadRepository<YouTubeUploadData> {
    private final YouTubeUploadJpaRepository jpa;
    private final EntityManager entities;

    public YouTubeUploadRepository(YouTubeUploadJpaRepository jpa, EntityManager entities) {
        this.jpa = jpa;
        this.entities = entities;
    }

    @Override
    public Optional<YouTubeUploadData> find(UUID accountId, UUID uploadId) {
        return jpa.findById(new UploadKey(accountId, uploadId)).map(YouTubeUploadRepository::toDomain);
    }

    @Override
    @Transactional
    public YouTubeUploadData save(YouTubeUploadData data) {
        UploadKey key = new UploadKey(data.accountId(), data.uploadId());
        YouTubeUploadEntity e = jpa.findById(key).orElseGet(() -> {
            YouTubeUploadEntity created = new YouTubeUploadEntity();
            created.key = key;
            created.upload = entities.getReference(UploadEntity.class, key);
            return created;
        });
        e.step = data.step();
        e.uploadUri = data.uploadUri();
        e.fileSize = data.fileSize();
        e.videoId = data.videoId();
        e.permalink = data.permalink();
        return toDomain(jpa.saveAndFlush(e));
    }

    private static YouTubeUploadData toDomain(YouTubeUploadEntity e) {
        return new YouTubeUploadData(e.key.accountId(), e.key.id(), e.step, e.uploadUri, e.fileSize, e.videoId,
                e.permalink);
    }
}
