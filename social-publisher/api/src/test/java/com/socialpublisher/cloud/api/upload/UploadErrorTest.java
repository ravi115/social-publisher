package com.socialpublisher.cloud.api.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.socialpublisher.cloud.api.PlatformCallException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class UploadErrorTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    private static PlatformCallException refused(int status, JsonNode body, String message) {
        return new PlatformCallException("internal call text", new RuntimeException("cause"), status, body, message,
                false);
    }

    @Test
    void platformAnswerWithAnErrorStatusHasSourcePlatformAndKeepsItsStatus() {
        UploadError error = UploadError.of(refused(403, json("{\"error\":{\"message\":\"Quota\",\"code\":403}}"),
                "Quota exceeded"));
        assertThat(error.source()).isEqualTo(ErrorSource.PLATFORM);
        assertThat(error.status()).isEqualTo(403);
        assertThat(error.detail()).isEqualTo("Quota exceeded");
        assertThat(error.platformError()).containsEntry("message", "Quota").containsEntry("code", 403);
    }

    @Test
    void platformCallMarkedAsNetworkHasSourceNetwork() {
        UploadError error = UploadError.of(PlatformCallException.network("connect failed to 10.0.0.5", new IOException()));
        assertThat(error.source()).isEqualTo(ErrorSource.NETWORK);
        assertThat(error.status()).isZero();
        assertThat(error.detail()).isEqualTo("The platform did not answer in time");
    }

    @Test
    void timeoutAndIoFailuresAnywhereInTheCauseChainHaveSourceNetwork() {
        assertThat(UploadError.of(new SocketTimeoutException("read timed out")).source())
                .isEqualTo(ErrorSource.NETWORK);
        assertThat(UploadError.of(new IllegalStateException("wrapped", new IOException("reset"))).source())
                .isEqualTo(ErrorSource.NETWORK);
    }

    @Test
    void anyOtherFailureHasSourceServiceWithAFixedDetail() {
        UploadError error = UploadError.of(new IllegalArgumentException("SELECT * FROM account WHERE token='abc'"));
        assertThat(error.source()).isEqualTo(ErrorSource.SERVICE);
        assertThat(error.detail()).isEqualTo("Internal error while posting");
    }

    @Test
    void noStackTraceOrExceptionTextAppearsInAnyDetailOrInTheStoredJson() {
        Exception boom = new IllegalStateException("password=hunter2 at com.socialpublisher.Secret.run(Secret.java:9)");
        UploadError service = UploadError.of(boom);
        UploadError network = UploadError.of(PlatformCallException.network("host 10.1.2.3 unreachable", boom));
        for (UploadError error : new UploadError[] {service, network}) {
            assertThat(error.detail()).doesNotContain("hunter2").doesNotContain("Secret.java")
                    .doesNotContain("at com.").doesNotContain("Exception");
            assertThat(error.toJson()).doesNotContain("hunter2").doesNotContain("Secret.java")
                    .doesNotContain("10.1.2.3");
        }
    }

    @Test
    void platformFailureDetailUsesThePlatformsOwnMessageNotTheExceptionMessage() {
        UploadError error = UploadError.of(refused(400, null, "Video is too long"));
        assertThat(error.detail()).isEqualTo("Video is too long");
        assertThat(error.toJson()).doesNotContain("internal call text");
    }

    @Test
    void detailIsCutAtFiveHundredCharacters() {
        UploadError error = UploadError.service("d".repeat(5000));
        assertThat(error.detail()).hasSize(500).endsWith("...");
        assertThat(UploadError.service("d".repeat(500)).detail()).hasSize(500).doesNotEndWith("...");
    }

    @Test
    void everyPlatformTextIsCutAtThreeHundredCharacters() {
        Map<String, Object> kept = UploadError.keep(json("{\"error\":{\"message\":\"" + "m".repeat(2000)
                + "\",\"type\":\"" + "t".repeat(2000) + "\",\"fbtrace_id\":\"" + "f".repeat(2000) + "\"}}"));
        assertThat(kept).containsKeys("message", "type", "fbtrace_id");
        kept.values().forEach(value -> assertThat(value.toString()).hasSize(300).endsWith("..."));
    }

    @Test
    void youTubeReasonIsTakenFromTheFirstEntryOfErrorsAndCut() {
        Map<String, Object> kept = UploadError.keep(json("{\"error\":{\"code\":403,\"message\":\"x\","
                + "\"errors\":[{\"reason\":\"" + "r".repeat(1000) + "\"}]}}"));
        assertThat(kept.get("reason").toString()).hasSize(300);
        assertThat(kept).containsEntry("code", 403);
    }

    @Test
    void unknownPlatformFieldsAreDropped() {
        Map<String, Object> kept = UploadError.keep(json(
                "{\"error\":{\"message\":\"m\",\"access_token\":\"leak\",\"internal_stack\":\"at Foo\",\"nested\":{\"a\":1}}}"));
        assertThat(kept).containsOnlyKeys("message");
    }

    @Test
    void replyThatIsNotAJsonObjectGivesNoPlatformFields() {
        assertThat(UploadError.keep(null)).isEmpty();
        assertThat(UploadError.keep(json("\"<html>Bad gateway</html>\""))).isEmpty();
        assertThat(UploadError.keep(json("[1,2,3]"))).isEmpty();
        UploadError error = UploadError.of(refused(502, json("\"<html>Bad gateway</html>\""), "Bad gateway"));
        assertThat(error.platformError()).isEmpty();
        assertThat(error.toJson()).doesNotContain("<html>");
    }

    @Test
    void storedJsonIsValidAndAtMostTwoThousandCharactersEvenForAHugeReply() {
        StringBuilder huge = new StringBuilder("{\"error\":{");
        for (String name : new String[] {"message", "type", "error_user_title", "error_user_msg", "fbtrace_id",
                "reason", "service_error_code"}) {
            huge.append('"').append(name).append("\":\"").append("x".repeat(100_000)).append("\",");
        }
        huge.append("\"code\":1,\"error_subcode\":2}}");
        UploadError error = UploadError.of(refused(500, json(huge.toString()), "y".repeat(100_000)));

        String stored = error.toJson();

        assertThat(stored.length()).isLessThanOrEqualTo(UploadError.MAX_LENGTH);
        JsonNode parsed = json(stored);
        assertThat(parsed.get("source").asString()).isEqualTo("PLATFORM");
        assertThat(parsed.get("status").asInt()).isEqualTo(500);
        assertThat(parsed.get("detail").asString()).isNotBlank();
    }

    @Test
    void storedJsonStaysWithinTheLimitWhenOnlyTheDetailIsHuge() {
        String stored = UploadError.service("z".repeat(1_000_000)).toJson();
        assertThat(stored.length()).isLessThanOrEqualTo(UploadError.MAX_LENGTH);
        assertThat(json(stored).get("source").asString()).isEqualTo("SERVICE");
    }

    @Test
    void storedJsonStaysWithinTheLimitWhenTextsNeedEscaping() {
        String nasty = "\"\\\n\t\u0001".repeat(300);
        UploadError error = UploadError.of(refused(400, json("{\"message\":" + JSON.writeValueAsString(nasty) + "}"), nasty));
        String stored = error.toJson();
        assertThat(stored.length()).isLessThanOrEqualTo(UploadError.MAX_LENGTH);
        assertThat(json(stored).get("source").asString()).isEqualTo("PLATFORM");
    }

    @Test
    void errorReadsBackFromItsStoredJson() {
        UploadError original = UploadError.of(refused(400, json("{\"error\":{\"message\":\"Bad\",\"code\":42}}"),
                "Bad request"));
        UploadError read = UploadError.fromJson(original.toJson());
        assertThat(read.source()).isEqualTo(ErrorSource.PLATFORM);
        assertThat(read.status()).isEqualTo(400);
        assertThat(read.detail()).isEqualTo("Bad request");
        assertThat(read.platformError()).containsEntry("message", "Bad").containsEntry("code", 42);
    }

    @Test
    void emptyStoredTextReadsBackAsNoError() {
        assertThat(UploadError.fromJson(null)).isNull();
        assertThat(UploadError.fromJson("  ")).isNull();
    }
}
