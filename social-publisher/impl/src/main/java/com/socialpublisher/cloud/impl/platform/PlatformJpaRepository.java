package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.PlatformType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlatformJpaRepository extends JpaRepository<PlatformEntity, UUID> {
    Optional<PlatformEntity> findByPlatform(PlatformType platform);
}
