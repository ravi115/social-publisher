package com.socialpublisher.cloud.impl.account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {
    Optional<AccountEntity> findByPlatformAndExternalId(String platform, String externalId);

    List<AccountEntity> findAllByOrderByPlatformAscDisplayNameAsc();
}
