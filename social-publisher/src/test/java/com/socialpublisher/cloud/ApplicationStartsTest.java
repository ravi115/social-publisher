package com.socialpublisher.cloud;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:starts",
        "OAUTH_REDIRECT_BASE=https://test.invalid/social-publisher",
        "APP_API_KEY=test-key",
        "APP_ENCRYPTION_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class ApplicationStartsTest {

    @Autowired
    PlatformRepository platforms;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void appConfigIsEncryptedInTheTableAndReadsBack() {
        var saved = platforms.insert(PlatformType.YOUTUBE, Map.of("client_secret", "very-secret"));
        String stored = jdbc.queryForObject("select app_config from platform", String.class);
        assertThat(stored).doesNotContain("very-secret");
        assertThat(platforms.findById(saved.id()).orElseThrow().appConfig()).containsEntry("client_secret", "very-secret");
        platforms.deleteById(saved.id());
    }
}
