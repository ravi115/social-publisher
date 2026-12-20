package com.socialpublisher.cloud.apitest;

import com.socialpublisher.cloud.apitest.mock.MockPlatform;
import io.karatelabs.junit6.Karate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

/**
 * Runs every feature against the application at baseUrl (or the replicas in replicaUrls), with the stateful
 * mock in place of the three platforms. The mock runs in this JVM, so a test can set a fault, read the call
 * log or release a held answer through its control API ({@code mockUrl} in karate-config.js).
 */
class ApiTest {
    private static MockPlatform platforms;

    @BeforeAll
    static void startMock() {
        platforms = MockPlatform.start(Integer.getInteger("mockPort", 9099));
    }

    @AfterAll
    static void stopMock() {
        platforms.stop();
    }

    @Karate.Test
    Karate api() {
        String[] features = System.getProperty("features", "classpath:features").split(",");
        Karate run = Karate.run(features);
        // The replica cases (features/replicas) kill and restart containers and take minutes: only when named.
        if (java.util.Arrays.stream(features).noneMatch(f -> f.contains("replicas"))) {
            run.tags("~@replicas");
        }
        return run;
    }
}
