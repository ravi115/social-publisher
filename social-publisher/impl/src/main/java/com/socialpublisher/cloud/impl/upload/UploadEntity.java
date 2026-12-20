package com.socialpublisher.cloud.impl.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "upload", indexes = {
        @Index(name = "ix_upload_due", columnList = "status,next_run_at"),
        @Index(name = "ix_upload_list", columnList = "account_id,created_at")})
public class UploadEntity {
    @EmbeddedId
    UploadKey key;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 20)
    PlatformType platform;

    @Enumerated(EnumType.STRING)
    @Column(name = "post_type", nullable = false, length = 20)
    PostType postType;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "request", nullable = false, length = Length.LONG32)
    String request;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    UploadStatus status;

    @Column(name = "error", length = 2000)
    String error;

    @Column(name = "attempts", nullable = false)
    int attempts;

    @Column(name = "next_run_at", nullable = false)
    Instant nextRunAt;

    @Column(name = "claimed_until")
    Instant claimedUntil;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;
}
