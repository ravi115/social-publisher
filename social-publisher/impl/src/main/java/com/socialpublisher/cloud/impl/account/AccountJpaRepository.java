package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.api.PlatformType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {
    Optional<AccountEntity> findByPlatform_IdAndExternalId(UUID platformId, String externalId);

    List<AccountEntity> findByPlatform_Platform(PlatformType platform);

    boolean existsByPlatform_Id(UUID platformId);
}
