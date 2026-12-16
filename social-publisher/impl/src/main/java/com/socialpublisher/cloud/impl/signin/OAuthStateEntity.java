package com.socialpublisher.cloud.impl.signin;

import com.socialpublisher.cloud.impl.platform.PlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "oauth_state")
public class OAuthStateEntity {
    @Id
    @Column(name = "state", length = 64)
    String state;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "platform_id", nullable = false)
    PlatformEntity platform;

    @Column(name = "expires_at", nullable = false)
    Instant expiresAt;

    protected OAuthStateEntity() {
    }

    OAuthStateEntity(String state, PlatformEntity platform, Instant expiresAt) {
        this.state = state;
        this.platform = platform;
        this.expiresAt = expiresAt;
    }
}
