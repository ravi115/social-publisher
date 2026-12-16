package com.socialpublisher.cloud.apitest;

import io.karatelabs.core.MockServer;
import io.karatelabs.junit6.Karate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

/** Runs every feature against the application at baseUrl, with a mock in place of the three platforms. */
class ApiTest {
    private static MockServer platforms;

    @BeforeAll
    static void startMock() {
        platforms = MockServer.feature("classpath:platforms-mock.feature")
                .host("0.0.0.0").port(Integer.getInteger("mockPort", 9099)).start();
    }

    @AfterAll
    static void stopMock() {
        platforms.stopAndWait();
    }

    @Karate.Test
    Karate api() {
        return Karate.run("classpath:features");
    }
}
