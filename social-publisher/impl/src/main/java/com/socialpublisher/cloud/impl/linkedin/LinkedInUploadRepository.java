package com.socialpublisher.cloud.impl.linkedin;

import com.socialpublisher.cloud.api.linkedin.LinkedInUploadData;
import com.socialpublisher.cloud.api.linkedin.UploadFile;
import com.socialpublisher.cloud.impl.upload.PlatformUploadRepository;
import com.socialpublisher.cloud.impl.upload.UploadEntity;
import com.socialpublisher.cloud.impl.upload.UploadKey;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class LinkedInUploadRepository implements PlatformUploadRepository<LinkedInUploadData> {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final LinkedInUploadJpaRepository jpa;
    private final EntityManager entities;

    public LinkedInUploadRepository(LinkedInUploadJpaRepository jpa, EntityManager entities) {
        this.jpa = jpa;
        this.entities = entities;
    }

    @Override
    public Optional<LinkedInUploadData> find(UUID accountId, UUID uploadId) {
        return jpa.findById(new UploadKey(accountId, uploadId)).map(LinkedInUploadRepository::toDomain);
    }

    @Override
    @Transactional
    public LinkedInUploadData save(LinkedInUploadData data) {
        UploadKey key = new UploadKey(data.accountId(), data.uploadId());
        LinkedInUploadEntity e = jpa.findById(key).orElseGet(() -> {
            LinkedInUploadEntity created = new LinkedInUploadEntity();
            created.key = key;
            created.upload = entities.getReference(UploadEntity.class, key);
            return created;
        });
        e.step = data.step();
        e.files = data.files().isEmpty() ? null : JSON.writeValueAsString(data.files());
        e.postUrn = data.postUrn();
        e.permalink = data.permalink();
        return toDomain(jpa.saveAndFlush(e));
    }

    private static LinkedInUploadData toDomain(LinkedInUploadEntity e) {
        List<UploadFile> files = e.files == null ? List.of()
                : JSON.readValue(e.files, new TypeReference<List<UploadFile>>() { });
        return new LinkedInUploadData(e.key.accountId(), e.key.id(), e.step, files, e.postUrn, e.permalink);
    }
}
