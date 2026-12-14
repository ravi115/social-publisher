package com.socialpublisher.cloud.impl.post;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.Length;

@Entity
@Table(name = "post")
class PostEntity {
    @Id
    UUID id;
    @Column(name = "account_id", nullable = false)
    UUID accountId;
    @Column(name = "idempotency_key", unique = true)
    String idempotencyKey;
    @Column(nullable = false, length = 32)
    String status;
    @Column(length = Length.LONG32)
    String title;
    @Column(length = Length.LONG32)
    String caption;
    @Column(name = "external_id")
    String externalId;
    @Column(length = Length.LONG32)
    String error;
    @Column(name = "created_at", nullable = false)
    Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;
}
