package com.socialpublisher.cloud.impl.account;

import com.socialpublisher.cloud.impl.platform.PlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "account", uniqueConstraints = @UniqueConstraint(columnNames = {"platform_id", "external_id"}))
public class AccountEntity {
    @Id
    UUID id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "platform_id", nullable = false)
    PlatformEntity platform;

    @Column(name = "external_id", nullable = false)
    String externalId;

    @Column(name = "username")
    String username;

    @Column(name = "display_name", nullable = false)
    String displayName;

    @Column(name = "picture_url", length = 2048)
    String pictureUrl;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "access_token", nullable = false, length = Length.LONG32)
    String accessToken;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "refresh_token", length = Length.LONG32)
    String refreshToken;

    @Column(name = "scopes", nullable = false, length = 1000)
    String scopes;

    @Column(name = "token_issued_at", nullable = false)
    Instant tokenIssuedAt;

    @Column(name = "expires_at")
    Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;
}
