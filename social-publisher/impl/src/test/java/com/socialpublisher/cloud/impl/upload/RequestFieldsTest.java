package com.socialpublisher.cloud.impl.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class RequestFieldsTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final RequestFields strict = fields(true);

    private static RequestFields fields(boolean httpsOnly) {
        return new RequestFields(new UploadProperties(null, null, null, null, null, null, httpsOnly, null));
    }

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    @Test
    void textReturnsNonBlankStringAndNullForMissingBlankOrNonString() {
        JsonNode node = json("{\"a\":\"x\",\"b\":\"  \",\"c\":5}");
        assertThat(strict.text(node, "a")).isEqualTo("x");
        assertThat(strict.text(node, "b")).isNull();
        assertThat(strict.text(node, "c")).isNull();
        assertThat(strict.text(node, "missing")).isNull();
    }

    @Test
    void requireTextNamesTheMissingField() {
        assertThatThrownBy(() -> strict.requireText(json("{}"), "commentary"))
                .isInstanceOf(InvalidRequestException.class).hasMessage("'commentary' is required");
        assertThatCode(() -> strict.requireText(json("{\"commentary\":\"hi\"}"), "commentary")).doesNotThrowAnyException();
    }

    @Test
    void linkAcceptsHttpsAndAbsentField() {
        assertThatCode(() -> strict.link(json("{\"u\":\"https://h.test/a.mp4\"}"), "u")).doesNotThrowAnyException();
        assertThatCode(() -> strict.link(json("{}"), "u")).doesNotThrowAnyException();
        assertThatCode(() -> strict.link(json("{\"u\":null}"), "u")).doesNotThrowAnyException();
    }

    @Test
    void linkRejectsPlainHttpWhenHttpsIsRequired() {
        assertThatThrownBy(() -> strict.link(json("{\"u\":\"http://h.test/a.mp4\"}"), "u"))
                .isInstanceOf(InvalidRequestException.class).hasMessage("'u' must be an HTTPS link");
    }

    @Test
    void linkAcceptsPlainHttpWhenHttpsIsNotRequired() {
        assertThatCode(() -> fields(false).link(json("{\"u\":\"http://h.test/a.mp4\"}"), "u"))
                .doesNotThrowAnyException();
    }

    @Test
    void linkRejectsOtherSchemesNoHostAndNonStringValues() {
        assertThatThrownBy(() -> strict.link(json("{\"u\":\"ftp://h.test/a\"}"), "u"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> strict.link(json("{\"u\":\"https:///a\"}"), "u"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> strict.link(json("{\"u\":\"not a link\"}"), "u"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> strict.link(json("{\"u\":5}"), "u")).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void requireLinkNeedsThePresenceAndAnHttpsValue() {
        assertThatThrownBy(() -> strict.requireLink(json("{}"), "video_url"))
                .hasMessage("'video_url' is required");
        assertThatThrownBy(() -> strict.requireLink(json("{\"video_url\":\"http://h.test/v\"}"), "video_url"))
                .hasMessage("'video_url' must be an HTTPS link");
        assertThatCode(() -> strict.requireLink(json("{\"video_url\":\"https://h.test/v\"}"), "video_url"))
                .doesNotThrowAnyException();
    }

    @Test
    void exactlyOneRejectsNeitherAndBoth() {
        assertThatThrownBy(() -> strict.exactlyOne(json("{}"), "Story: ", "image_url", "video_url"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("Story: send exactly one of 'image_url' or 'video_url'");
        assertThatThrownBy(() -> strict.exactlyOne(json("{\"image_url\":\"https://h/a\",\"video_url\":\"https://h/b\"}"),
                "Story: ", "image_url", "video_url")).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void exactlyOneAcceptsOneAndChecksItIsHttps() {
        assertThatCode(() -> strict.exactlyOne(json("{\"image_url\":\"https://h.test/a\"}"), "", "image_url", "video_url"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> strict.exactlyOne(json("{\"video_url\":\"http://h.test/a\"}"), "", "image_url",
                "video_url")).hasMessage("'video_url' must be an HTTPS link");
    }

    @Test
    void addressAcceptsHttpAndHttpsWithAHost() {
        assertThat(RequestFields.address("https://h.test/a?x=1").getHost()).isEqualTo("h.test");
        assertThat(RequestFields.address("HTTP://h.test/a").getHost()).isEqualTo("h.test");
    }

    @Test
    void addressRejectsOtherSchemesMissingHostAndInvalidText() {
        assertThatThrownBy(() -> RequestFields.address("file:///etc/passwd"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> RequestFields.address("https:///a")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> RequestFields.address("a b")).isInstanceOf(InvalidRequestException.class)
                .hasMessage("The file link is not a valid address");
    }
}
