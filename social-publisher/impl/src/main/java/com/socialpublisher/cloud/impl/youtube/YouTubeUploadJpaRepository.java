package com.socialpublisher.cloud.impl.youtube;

import com.socialpublisher.cloud.impl.upload.UploadKey;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YouTubeUploadJpaRepository extends JpaRepository<YouTubeUploadEntity, UploadKey> {
}
