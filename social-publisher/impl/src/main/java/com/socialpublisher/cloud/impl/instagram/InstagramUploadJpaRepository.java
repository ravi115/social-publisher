package com.socialpublisher.cloud.impl.instagram;

import com.socialpublisher.cloud.impl.upload.UploadKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstagramUploadJpaRepository extends JpaRepository<InstagramUploadEntity, UploadKey> {
}
