package com.socialpublisher.cloud.apitest.mock;

import io.karatelabs.junit6.Karate;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;

/** Runs mockcheck/control.feature against the mock, so the control API is proven from Karate too, with karate-config.js. */
@Tag("mock")
class ControlFeatureTest {
    private static MockPlatform mock;

    @BeforeAll
    static void start() {
        mock = MockPlatform.start(Integer.getInteger("mockPort", 9099));
    }

    @AfterAll
    static void stop() {
        mock.stop();
    }

    @Karate.Test
    Karate control() {
        return Karate.run("classpath:mockcheck/control.feature");
    }
}
