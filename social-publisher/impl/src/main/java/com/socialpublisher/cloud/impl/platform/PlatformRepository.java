package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.config.TokenCipher;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The only class that sees the encrypted app_config. */
@Repository
public class PlatformRepository {
    private final PlatformJpaRepository jpa;
    private final TokenCipher cipher;
    private final JsonMapper json;
    private final AppProperties properties;

    public PlatformRepository(PlatformJpaRepository jpa, TokenCipher cipher, JsonMapper json, AppProperties properties) {
        this.jpa = jpa;
        this.cipher = cipher;
        this.json = json;
        this.properties = properties;
    }

    public PlatformRegistration insert(PlatformType platform, Map<String, String> appConfig) {
        PlatformEntity entity = new PlatformEntity();
        entity.id = UUID.randomUUID();
        entity.platform = platform;
        entity.enabled = true;
        entity.createdAt = now();
        entity.updatedAt = entity.createdAt;
        entity.appConfig = encrypt(appConfig);
        return toDomain(jpa.saveAndFlush(entity));
    }

    public PlatformRegistration save(PlatformRegistration registration) {
        PlatformEntity entity = jpa.findById(registration.id()).orElseThrow();
        entity.appConfig = encrypt(registration.appConfig());
        entity.enabled = registration.enabled();
        entity.statusMessage = registration.statusMessage();
        entity.updatedAt = now();
        return toDomain(jpa.saveAndFlush(entity));
    }

    public Optional<PlatformRegistration> findById(UUID id) {
        return jpa.findById(id).map(this::toDomain);
    }

    public Optional<PlatformRegistration> findByPlatform(PlatformType platform) {
        return jpa.findByPlatform(platform).map(this::toDomain);
    }

    public List<PlatformRegistration> findAll() {
        return jpa.findAll().stream().map(this::toDomain)
                .sorted(Comparator.comparing(PlatformRegistration::platform)).toList();
    }

    public void deleteById(UUID id) {
        jpa.deleteById(id);
    }

    private String encrypt(Map<String, String> appConfig) {
        return cipher.encrypt(json.writeValueAsString(appConfig));
    }

    private PlatformRegistration toDomain(PlatformEntity e) {
        Map<String, String> config = json.readValue(cipher.decrypt(e.appConfig), new TypeReference<>() {
        });
        return new PlatformRegistration(e.id, e.platform, config, e.enabled, e.statusMessage,
                properties.callbackUrl(e.platform), e.createdAt, e.updatedAt);
    }

    /** Databases keep microseconds; returning the same precision keeps responses stable. */
    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
