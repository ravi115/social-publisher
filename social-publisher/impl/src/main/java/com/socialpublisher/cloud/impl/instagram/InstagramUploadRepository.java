package com.socialpublisher.cloud.impl.instagram;

import com.socialpublisher.cloud.api.instagram.InstagramUploadData;
import com.socialpublisher.cloud.impl.upload.PlatformUploadRepository;
import com.socialpublisher.cloud.impl.upload.UploadEntity;
import com.socialpublisher.cloud.impl.upload.UploadKey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class InstagramUploadRepository implements PlatformUploadRepository<InstagramUploadData> {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final InstagramUploadJpaRepository jpa;
    private final jakarta.persistence.EntityManager entities;

    public InstagramUploadRepository(InstagramUploadJpaRepository jpa, jakarta.persistence.EntityManager entities) {
        this.jpa = jpa;
        this.entities = entities;
    }

    @Override
    public Optional<InstagramUploadData> find(UUID accountId, UUID uploadId) {
        return jpa.findById(new UploadKey(accountId, uploadId)).map(InstagramUploadRepository::toDomain);
    }

    @Override
    @Transactional
    public InstagramUploadData save(InstagramUploadData data) {
        UploadKey key = new UploadKey(data.accountId(), data.uploadId());
        InstagramUploadEntity e = jpa.findById(key).orElseGet(() -> {
            InstagramUploadEntity created = new InstagramUploadEntity();
            created.key = key;
            created.upload = entities.getReference(UploadEntity.class, key);
            return created;
        });
        e.containerId = data.containerId();
        e.itemContainerIds = data.itemContainerIds().isEmpty() ? null : JSON.writeValueAsString(data.itemContainerIds());
        e.mediaId = data.mediaId();
        e.permalink = data.permalink();
        return toDomain(jpa.saveAndFlush(e));
    }

    private static InstagramUploadData toDomain(InstagramUploadEntity e) {
        List<String> items = e.itemContainerIds == null ? List.of()
                : JSON.readValue(e.itemContainerIds, new TypeReference<List<String>>() { });
        return new InstagramUploadData(e.key.accountId(), e.key.id(), e.containerId, items, e.mediaId, e.permalink);
    }
}
