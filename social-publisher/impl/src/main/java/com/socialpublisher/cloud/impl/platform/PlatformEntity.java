package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.PlatformType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "platform")
public class PlatformEntity {
    @Id
    UUID id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "platform", nullable = false, unique = true, length = 32)
    PlatformType platform;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "app_config", nullable = false, length = Length.LONG32)
    String appConfig;

    @Column(name = "enabled", nullable = false)
    boolean enabled;

    @Column(name = "status_message")
    String statusMessage;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    public PlatformType platformType() {
        return platform;
    }
}
