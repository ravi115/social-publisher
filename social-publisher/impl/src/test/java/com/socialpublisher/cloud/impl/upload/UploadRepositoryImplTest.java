package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadStatus;
import com.socialpublisher.cloud.impl.JpaTestApplication;
import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(classes = JpaTestApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.datasource.url=jdbc:h2:mem:uploads;DB_CLOSE_DELAY=-1",
                "spring.jpa.hibernate.ddl-auto=create-drop", "app.api-key=test-key",
                "app.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "app.oauth-redirect-base=https://test.invalid/social-publisher"})
class UploadRepositoryImplTest {
    private static final Duration LEASE = Duration.ofSeconds(60);

    @Autowired
    UploadRepositoryImpl uploads;
    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void emptyTable() {
        jdbc.update("delete from upload");
    }

    private Upload accepted(UUID account, UUID id, Instant due) {
        Instant now = Instant.now();
        return uploads.save(new Upload(account, id, PlatformType.YOUTUBE, PostType.VIDEO,
                JsonMapper.builder().build().readTree("{\"video_url\":\"https://x/v.mp4\"}"), UploadStatus.ACCEPTED,
                null, 0, due, null, now, now));
    }

    @Test
    void oneClaimantWinsARaceBetweenTwoThreads() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 20; round++) {
                jdbc.update("delete from upload");
                Instant now = Instant.now();
                accepted(UUID.randomUUID(), UUID.randomUUID(), now.minusSeconds(5));
                CountDownLatch start = new CountDownLatch(1);
                List<Future<List<Upload>>> results = new ArrayList<>();
                for (int t = 0; t < 2; t++) {
                    results.add(pool.submit(() -> {
                        start.await();
                        return uploads.claimDue(5, now, LEASE);
                    }));
                }
                start.countDown();
                int won = 0;
                for (Future<List<Upload>> result : results) {
                    won += result.get().size();
                }
                assertThat(won).as("claimants that won in round %d", round).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void aClaimedRowIsSkippedUntilTheLeaseEnds() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        UUID account = UUID.randomUUID();
        accepted(account, UUID.randomUUID(), now.minusSeconds(1));

        assertThat(uploads.claimDue(5, now, LEASE)).hasSize(1);
        assertThat(uploads.claimDue(5, now.plusSeconds(30), LEASE)).isEmpty();
        assertThat(uploads.claimDue(5, now.plusSeconds(61), LEASE)).hasSize(1);
    }

    @Test
    void finishingAStepReleasesTheClaimAndSchedulesTheNextRun() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        UUID account = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        accepted(account, id, now.minusSeconds(1));
        Upload claimed = uploads.claimDue(1, now, LEASE).getFirst();
        assertThat(claimed.claimedUntil()).isNotNull();

        uploads.update(new UploadKey(account, id), new UploadChange(UploadStatus.PROCESSING, 1, now.plusSeconds(10), null));

        Upload after = uploads.find(account, id).orElseThrow();
        assertThat(after.claimedUntil()).isNull();
        assertThat(after.status()).isEqualTo(UploadStatus.PROCESSING);
        assertThat(uploads.claimDue(1, now, LEASE)).isEmpty();
        assertThat(uploads.claimDue(1, now.plusSeconds(11), LEASE)).hasSize(1);
    }

    @Test
    void finishedUploadsAreNeverClaimed() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        UUID account = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        accepted(account, id, now.minusSeconds(1));
        uploads.update(new UploadKey(account, id), new UploadChange(UploadStatus.PUBLISHED, 1, now.minusSeconds(1), null));
        assertThat(uploads.claimDue(5, now, LEASE)).isEmpty();
        assertThat(uploads.hasActive(account)).isFalse();
    }

    @Test
    void atMostOneUploadPerAccountIsClaimedAtATime() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        UUID account = UUID.randomUUID();
        accepted(account, UUID.randomUUID(), now.minusSeconds(2));
        accepted(account, UUID.randomUUID(), now.minusSeconds(1));
        UUID other = UUID.randomUUID();
        accepted(other, UUID.randomUUID(), now.minusSeconds(1));

        List<Upload> won = uploads.claimDue(10, now, LEASE);

        assertThat(won).extracting(Upload::accountId).containsExactlyInAnyOrder(account, other);
    }

    @Test
    void twoReplicasClaimingTwoRowsOfOneAccountAtOnceTakeOnlyOne() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 100; round++) {
                jdbc.update("delete from upload");
                Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
                UUID account = UUID.randomUUID();
                UUID[] rows = {UUID.randomUUID(), UUID.randomUUID()};
                accepted(account, rows[0], now.minusSeconds(5));
                accepted(account, rows[1], now.minusSeconds(4));
                CountDownLatch start = new CountDownLatch(1);
                List<Future<Boolean>> results = new ArrayList<>();
                for (UUID row : rows) {
                    // Each replica goes for a different row of the same account, as when their reads interleave.
                    results.add(pool.submit(() -> {
                        start.await();
                        return uploads.claim(account, row, now, LEASE);
                    }));
                }
                start.countDown();
                int won = 0;
                for (Future<Boolean> result : results) {
                    won += result.get() ? 1 : 0;
                }
                assertThat(won).as("rows of one account claimed at once in round %d", round).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void theSameIdUnderAnotherAccountIsNotFound() {
        UUID id = UUID.randomUUID();
        UUID owner = UUID.randomUUID();
        accepted(owner, id, Instant.now());

        assertThat(uploads.find(owner, id)).isPresent();
        assertThat(uploads.find(UUID.randomUUID(), id)).isEmpty();
    }

    @Test
    void theSameIdUnderTwoAccountsAreTwoSeparateRows() {
        UUID id = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        accepted(first, id, Instant.now());
        accepted(second, id, Instant.now());

        assertThat(jdbc.queryForObject("select count(*) from upload", Integer.class)).isEqualTo(2);
        assertThat(uploads.find(first, id).orElseThrow().accountId()).isEqualTo(first);
        assertThat(uploads.find(second, id).orElseThrow().accountId()).isEqualTo(second);
    }

    @Test
    void noRepositoryMethodReadsOrChangesARowWithoutAnAccount() {
        // Every method except the worker's claim takes the account (directly, in the key, or in the upload).
        for (Method method : UploadRepository.class.getDeclaredMethods()) {
            if (method.getName().equals("claimDue")) {
                continue;
            }
            Class<?> first = method.getParameterTypes()[0];
            assertThat(first).as(method.getName())
                    .isIn(UUID.class, UploadKey.class, Upload.class);
        }
        assertThat(UploadJpaRepository.class.getGenericInterfaces()[0].getTypeName()).endsWith("UploadKey>");
    }

    @Test
    void listingReturnsOnlyTheAccountsOwnUploads() {
        UUID mine = UUID.randomUUID();
        accepted(mine, UUID.randomUUID(), Instant.now());
        accepted(mine, UUID.randomUUID(), Instant.now());
        accepted(UUID.randomUUID(), UUID.randomUUID(), Instant.now());

        var page = uploads.list(mine, new com.socialpublisher.cloud.api.upload.UploadFilter(null, null, null), 0, 10);

        assertThat(page.total()).isEqualTo(2);
        assertThat(page.items()).allMatch(u -> u.accountId().equals(mine));
    }

    @Test
    void deletingAnAccountRemovesOnlyItsUploads() {
        UUID gone = UUID.randomUUID();
        UUID kept = UUID.randomUUID();
        accepted(gone, UUID.randomUUID(), Instant.now());
        accepted(kept, UUID.randomUUID(), Instant.now());

        uploads.deleteByAccount(gone);

        assertThat(jdbc.queryForObject("select count(*) from upload", Integer.class)).isEqualTo(1);
        assertThat(uploads.hasActive(kept)).isTrue();
    }
}
