package com.socialpublisher.cloud.impl.linkedin;

import com.socialpublisher.cloud.impl.upload.UploadKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkedInUploadJpaRepository extends JpaRepository<LinkedInUploadEntity, UploadKey> {
}
