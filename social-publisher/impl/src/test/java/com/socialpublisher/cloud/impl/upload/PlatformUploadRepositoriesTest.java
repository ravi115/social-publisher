package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.instagram.InstagramUploadData;
import com.socialpublisher.cloud.api.linkedin.LinkedInStep;
import com.socialpublisher.cloud.api.linkedin.LinkedInUploadData;
import com.socialpublisher.cloud.api.linkedin.UploadFile;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.api.youtube.YouTubeStep;
import com.socialpublisher.cloud.api.youtube.YouTubeUploadData;
import com.socialpublisher.cloud.impl.JpaTestApplication;
import com.socialpublisher.cloud.impl.instagram.InstagramUploadRepository;
import com.socialpublisher.cloud.impl.linkedin.LinkedInUploadRepository;
import com.socialpublisher.cloud.impl.youtube.YouTubeUploadRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = JpaTestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.datasource.url=jdbc:h2:mem:platformuploads;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop", "app.api-key=test-key",
                "app.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "app.oauth-redirect-base=https://test.invalid/social-publisher"})
class PlatformUploadRepositoriesTest {
    @Autowired
    UploadRepositoryImpl uploads;
    @Autowired
    UploadJpaRepository uploadRows;
    @Autowired
    YouTubeUploadRepository youtube;
    @Autowired
    InstagramUploadRepository instagram;
    @Autowired
    LinkedInUploadRepository linkedin;
    @Autowired
    JdbcTemplate jdbc;

    private UUID account;
    private UUID id;

    @BeforeEach
    void anUploadRow() {
        jdbc.update("delete from upload");
        account = UUID.randomUUID();
        id = UUID.randomUUID();
        Instant now = Instant.now();
        uploads.save(new Upload(account, id, PlatformType.YOUTUBE, PostType.VIDEO,
                JsonMapper.builder().build().readTree("{}"), UploadStatus.ACCEPTED, null, 0, now, null, now, now));
    }

    private int rows(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void youTubeRepositorySavesAndReadsOnlyItsOwnTable() {
        youtube.save(YouTubeUploadData.empty(account, id).started("https://upload/uri", 1234L)
                .uploaded("vid1", "https://youtu.be/vid1", YouTubeStep.COVER));

        assertThat(rows("youtube_upload")).isEqualTo(1);
        assertThat(rows("instagram_upload")).isZero();
        assertThat(rows("linkedin_upload")).isZero();
        YouTubeUploadData read = youtube.find(account, id).orElseThrow();
        assertThat(read.videoId()).isEqualTo("vid1");
        assertThat(read.permalink()).isEqualTo("https://youtu.be/vid1");
        assertThat(read.step()).isEqualTo(YouTubeStep.COVER);
        assertThat(read.fileSize()).isEqualTo(1234L);
    }

    @Test
    void instagramRepositorySavesAndReadsOnlyItsOwnTable() {
        instagram.save(new InstagramUploadData(account, id, "container-1", List.of("c1", "c2"), "media-9",
                "https://instagram.com/p/9"));

        assertThat(rows("instagram_upload")).isEqualTo(1);
        assertThat(rows("youtube_upload")).isZero();
        assertThat(rows("linkedin_upload")).isZero();
        InstagramUploadData read = instagram.find(account, id).orElseThrow();
        assertThat(read.itemContainerIds()).containsExactly("c1", "c2");
        assertThat(read.mediaId()).isEqualTo("media-9");
        assertThat(read.postId()).isEqualTo("media-9");
    }

    @Test
    void linkedInRepositorySavesAndReadsOnlyItsOwnTable() {
        UploadFile file = UploadFile.of("IMAGE", "https://x/a.png");
        linkedin.save(new LinkedInUploadData(account, id, LinkedInStep.POST, List.of(file), "urn:li:share:1",
                "https://linkedin.com/feed/update/urn:li:share:1"));

        assertThat(rows("linkedin_upload")).isEqualTo(1);
        assertThat(rows("youtube_upload")).isZero();
        assertThat(rows("instagram_upload")).isZero();
        LinkedInUploadData read = linkedin.find(account, id).orElseThrow();
        assertThat(read.files()).extracting(UploadFile::url).containsExactly("https://x/a.png");
        assertThat(read.postUrn()).isEqualTo("urn:li:share:1");
    }

    @Test
    void savingTwiceUpdatesTheSameRow() {
        youtube.save(YouTubeUploadData.empty(account, id));
        youtube.save(YouTubeUploadData.empty(account, id).uploaded("v", "https://youtu.be/v", YouTubeStep.SEND));
        assertThat(rows("youtube_upload")).isEqualTo(1);
        assertThat(youtube.find(account, id).orElseThrow().videoId()).isEqualTo("v");
    }

    @Test
    void aPlatformRepositoryNeverReturnsAnotherPlatformsRow() {
        youtube.save(YouTubeUploadData.empty(account, id));
        assertThat(instagram.find(account, id)).isEmpty();
        assertThat(linkedin.find(account, id)).isEmpty();
    }

    @Test
    void aRowUnderAnotherAccountIsNotFound() {
        youtube.save(YouTubeUploadData.empty(account, id));
        assertThat(youtube.find(UUID.randomUUID(), id)).isEmpty();
    }

    @Test
    void deletingTheUploadDeletesItsPlatformRow() {
        youtube.save(YouTubeUploadData.empty(account, id));
        instagram.save(InstagramUploadData.empty(account, id));
        linkedin.save(LinkedInUploadData.empty(account, id));

        uploadRows.deleteById(new UploadKey(account, id));

        assertThat(rows("upload")).isZero();
        assertThat(rows("youtube_upload")).isZero();
        assertThat(rows("instagram_upload")).isZero();
        assertThat(rows("linkedin_upload")).isZero();
    }

    @Test
    void deletingAnAccountsUploadsDeletesTheirPlatformRows() {
        youtube.save(YouTubeUploadData.empty(account, id));

        uploads.deleteByAccount(account);

        assertThat(rows("youtube_upload")).isZero();
    }
}
