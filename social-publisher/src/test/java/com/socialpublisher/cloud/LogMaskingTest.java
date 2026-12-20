package com.socialpublisher.cloud;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.core.Appender;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Formats events with the pattern of the real logback-spring.xml, in a context of its own. */
class LogMaskingTest {
    private LoggerContext context;
    private PatternLayoutEncoder encoder;

    @BeforeEach
    void loadTheApplicationsLogbackConfiguration() throws Exception {
        URL config = getClass().getClassLoader().getResource("logback-spring.xml");
        assertThat(config).as("logback-spring.xml on the classpath").isNotNull();
        context = new LoggerContext();
        context.setMDCAdapter(new ch.qos.logback.classic.util.LogbackMDCAdapter());
        JoranConfigurator configurator = new JoranConfigurator();
        configurator.setContext(context);
        configurator.doConfigure(config);
        Appender<?> console = context.getLogger("ROOT").getAppender("CONSOLE");
        encoder = (PatternLayoutEncoder) ((ch.qos.logback.core.OutputStreamAppender<?>) console).getEncoder();
    }

    @AfterEach
    void stop() {
        context.stop();
    }

    private String line(String message, Throwable error) {
        LoggingEvent event = new LoggingEvent(getClass().getName(), context.getLogger("test"), Level.INFO, message,
                error, null);
        return new String(encoder.encode(event), StandardCharsets.UTF_8);
    }

    private String line(String message) {
        return line(message, null);
    }

    @Test
    void accessTokenInAMessageIsMasked() {
        assertThat(line("call failed access_token=ya29.SECRET-VALUE&x=1")).doesNotContain("ya29.SECRET-VALUE")
                .contains("access_token=***");
    }

    @Test
    void refreshTokenInAMessageIsMasked() {
        assertThat(line("refresh_token=1//REFRESH-SECRET done")).doesNotContain("REFRESH-SECRET");
    }

    @Test
    void clientSecretInAMessageIsMasked() {
        assertThat(line("client_secret=GOCSPX-TOPSECRET")).doesNotContain("GOCSPX-TOPSECRET");
    }

    @Test
    void loginCodeAndStateInAMessageAreMasked() {
        String masked = line("GET /callback/youtube?code=4/0AX4-LOGINCODE&state=STATE-12345");
        assertThat(masked).doesNotContain("LOGINCODE").doesNotContain("STATE-12345");
    }

    @Test
    void bearerTokenInAMessageIsMasked() {
        assertThat(line("Authorization: Bearer eyJhbGciOi.PAYLOAD.SIGNATURE")).doesNotContain("eyJhbGciOi")
                .doesNotContain("SIGNATURE");
    }

    @Test
    void inputTokenAndSignedLinkSecretsAreMasked() {
        String masked = line("https://s3.test/file?X-Amz-Signature=abcdef123456&X-Amz-Credential=AKIA-KEY/20260101");
        assertThat(masked).doesNotContain("abcdef123456").doesNotContain("AKIA-KEY");
        assertThat(line("debug input_token=INPUTTOKEN-1")).doesNotContain("INPUTTOKEN-1");
    }

    @Test
    void jsonTokenFieldsInAMessageAreMasked() {
        String masked = line("body {\"access_token\":\"JSON-ACCESS\",\"refresh_token\" : \"JSON-REFRESH\","
                + "\"client_secret\":\"JSON-SECRET\"}");
        assertThat(masked).doesNotContain("JSON-ACCESS").doesNotContain("JSON-REFRESH").doesNotContain("JSON-SECRET");
    }

    @Test
    void secretsInAnExceptionMessageAndStackTraceAreMasked() {
        Exception error = new IllegalStateException("401 for https://api.test/x?access_token=EXC-TOKEN-777");
        String masked = line("Platform call failed", error);
        assertThat(masked).doesNotContain("EXC-TOKEN-777").contains("IllegalStateException");
    }

    @Test
    void maskingIsNotCaseSensitive() {
        assertThat(line("ACCESS_TOKEN=UPPER-SECRET")).doesNotContain("UPPER-SECRET");
    }

    @Test
    void ordinaryTextIsLeftAsItIs() {
        String text = line("Upload 7 moved to PROCESSING in 42 ms");
        assertThat(text).contains("Upload 7 moved to PROCESSING in 42 ms");
    }

    @Test
    void everyLineStartsWithATimestampAndEndsWithANewline() {
        String text = line("hello");
        assertThat(text).matches("(?s)\\d{4}-\\d{2}-\\d{2}T.*hello\\R");
    }
}
