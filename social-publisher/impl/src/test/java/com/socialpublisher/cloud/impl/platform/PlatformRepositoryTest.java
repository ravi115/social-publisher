package com.socialpublisher.cloud.impl.platform;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.JpaTestApplication;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(classes = JpaTestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.datasource.url=jdbc:h2:mem:platforms;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop", "app.api-key=test-key",
                "app.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "app.oauth-redirect-base=https://test.invalid/social-publisher"})
class PlatformRepositoryTest {
    @Autowired
    PlatformRepository platforms;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void emptyTable() {
        jdbc.update("delete from platform");
    }

    @Test
    void appConfigIsEncryptedInTheTable() {
        platforms.insert(PlatformType.LINKEDIN, Map.of("client_id", "visible-id", "client_secret", "very-secret"));
        String stored = jdbc.queryForObject("select app_config from platform", String.class);
        assertThat(stored).isNotBlank().doesNotContain("very-secret").doesNotContain("visible-id")
                .doesNotContain("client_secret");
    }

    @Test
    void appConfigReadsBackTheSame() {
        Map<String, String> config = Map.of("client_id", "id", "client_secret", "s3cret", "scope", "a b");
        PlatformRegistration saved = platforms.insert(PlatformType.YOUTUBE, config);
        assertThat(platforms.findById(saved.id()).orElseThrow().appConfig()).isEqualTo(config);
        assertThat(platforms.findByPlatform(PlatformType.YOUTUBE).orElseThrow().appConfig()).isEqualTo(config);
    }

    @Test
    void savingChangesUpdatesTheSameRowAndKeepsItEncrypted() {
        PlatformRegistration inserted = platforms.insert(PlatformType.YOUTUBE, Map.of("client_secret", "old"));
        PlatformRegistration changed = new PlatformRegistration(inserted.id(), inserted.platform(),
                Map.of("client_secret", "new-secret"), false, "down", inserted.callbackUrl(), inserted.createdAt(),
                inserted.updatedAt());
        PlatformRegistration saved = platforms.save(changed);

        assertThat(jdbc.queryForObject("select count(*) from platform", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select app_config from platform", String.class)).doesNotContain("new-secret");
        assertThat(saved.appConfig()).containsEntry("client_secret", "new-secret");
        assertThat(saved.enabled()).isFalse();
        assertThat(saved.statusMessage()).isEqualTo("down");
        assertThat(saved.updatedAt()).isAfterOrEqualTo(inserted.updatedAt());
    }

    @Test
    void sameConfigEncryptsToDifferentTextEachTime() {
        platforms.insert(PlatformType.YOUTUBE, Map.of("client_secret", "same"));
        platforms.insert(PlatformType.LINKEDIN, Map.of("client_secret", "same"));
        var stored = jdbc.queryForList("select app_config from platform", String.class);
        assertThat(stored).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void callbackAddressComesFromTheConfiguredBase() {
        PlatformRegistration saved = platforms.insert(PlatformType.INSTAGRAM, Map.of("client_id", "x"));
        assertThat(saved.callbackUrl()).isEqualTo("https://test.invalid/social-publisher/callback/instagram");
    }
}
