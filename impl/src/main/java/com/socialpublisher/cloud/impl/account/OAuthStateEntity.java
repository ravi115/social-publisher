package com.socialpublisher.cloud.impl.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "oauth_state")
class OAuthStateEntity {
    @Id
    @Column(length = 64)
    String state;
    @Column(nullable = false, length = 32)
    String platform;
    @Column(name = "expires_at", nullable = false)
    Instant expiresAt;

    protected OAuthStateEntity() {
    }

    OAuthStateEntity(String state, String platform, Instant expiresAt) {
        this.state = state;
        this.platform = platform;
        this.expiresAt = expiresAt;
    }
}
