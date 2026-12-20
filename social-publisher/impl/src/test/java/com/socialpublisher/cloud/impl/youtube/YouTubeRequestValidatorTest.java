package com.socialpublisher.cloud.impl.youtube;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.upload.RequestFields;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class YouTubeRequestValidatorTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final YouTubeRequestValidator validator = new YouTubeRequestValidator(
            new RequestFields(new UploadProperties(null, null, null, null, null, null, true, null)));

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    @Test
    void validatorBelongsToYouTube() {
        assertThat(validator.platform()).isEqualTo(PlatformType.YOUTUBE);
    }

    @Test
    void videoUrlIsRequired() {
        assertThatThrownBy(() -> validator.validate(PostType.VIDEO, json("{}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("video_url");
        assertThatThrownBy(() -> validator.validate(PostType.VIDEO, json("{\"video_url\":\"\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("video_url");
    }

    @Test
    void videoUrlMustBeHttps() {
        assertThatThrownBy(() -> validator.validate(PostType.VIDEO, json("{\"video_url\":\"http://x.test/v.mp4\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("video_url")
                .hasMessageContaining("HTTPS");
        assertThatThrownBy(() -> validator.validate(PostType.VIDEO, json("{\"video_url\":\"ftp://x.test/v.mp4\"}")))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void thumbnailUrlMustBeHttpsWhenGiven() {
        assertThatThrownBy(() -> validator.validate(PostType.VIDEO,
                json("{\"video_url\":\"https://x.test/v.mp4\",\"thumbnail_url\":\"http://x.test/t.png\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("thumbnail_url");
    }

    @Test
    void privacyLeftOutIsAllowed() {
        assertThatCode(() -> validator.validate(PostType.VIDEO,
                json("{\"video_url\":\"https://x.test/v.mp4\",\"thumbnail_url\":\"https://x.test/t.png\"}")))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(PostType.VIDEO, json("{\"video_url\":\"https://x.test/v.mp4\"}")))
                .doesNotThrowAnyException();
    }

    @Test
    void everyOtherPostTypeIsRejected() {
        for (PostType type : PostType.values()) {
            if (type != PostType.VIDEO) {
                assertThatThrownBy(() -> validator.validate(type, json("{\"video_url\":\"https://x.test/v.mp4\"}")))
                        .as(type.name()).isInstanceOf(InvalidRequestException.class);
            }
        }
    }
}
