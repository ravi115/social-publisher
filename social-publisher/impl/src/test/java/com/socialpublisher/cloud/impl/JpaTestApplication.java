package com.socialpublisher.cloud.impl;

import com.socialpublisher.cloud.impl.account.AccountRepository;
import com.socialpublisher.cloud.impl.config.AppProperties;
import com.socialpublisher.cloud.impl.config.TokenCipher;
import com.socialpublisher.cloud.impl.instagram.InstagramUploadRepository;
import com.socialpublisher.cloud.impl.linkedin.LinkedInUploadRepository;
import com.socialpublisher.cloud.impl.platform.PlatformRepository;
import com.socialpublisher.cloud.impl.upload.UploadRepositoryImpl;
import com.socialpublisher.cloud.impl.youtube.YouTubeUploadRepository;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/** The database layer (entities and Spring Data repositories are found from this package) of the application on in-memory H2, for the repository tests. No web server, no Docker. */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableConfigurationProperties(AppProperties.class)
@Import({TokenCipher.class, AccountRepository.class, PlatformRepository.class, UploadRepositoryImpl.class,
        YouTubeUploadRepository.class, InstagramUploadRepository.class, LinkedInUploadRepository.class})
public class JpaTestApplication {
    public static final String[] PROPERTIES = {
            "spring.datasource.url=jdbc:h2:mem:repositories;DB_CLOSE_DELAY=-1",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "app.api-key=test-key",
            "app.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "app.oauth-redirect-base=https://test.invalid/social-publisher"
    };
}
