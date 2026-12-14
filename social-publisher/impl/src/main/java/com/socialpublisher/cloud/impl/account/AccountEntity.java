package com.socialpublisher.cloud.impl.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.Length;

/** Enums are kept as plain strings so a new platform never needs a schema change. */
@Entity
@Table(name = "account", uniqueConstraints = @UniqueConstraint(columnNames = {"platform", "external_id"}))
class AccountEntity {
    @Id
    UUID id;
    @Column(nullable = false, length = 32)
    String platform;
    @Column(name = "external_id", nullable = false)
    String externalId;
    @Column(name = "display_name", nullable = false)
    String displayName;
    @Column(name = "access_token_enc", nullable = false, length = Length.LONG32)
    String accessTokenEnc;
    @Column(name = "refresh_token_enc", length = Length.LONG32)
    String refreshTokenEnc;
    @Column(name = "expires_at")
    Instant expiresAt;
    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;
}
