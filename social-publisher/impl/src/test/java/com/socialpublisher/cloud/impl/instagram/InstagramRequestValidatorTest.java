package com.socialpublisher.cloud.impl.instagram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.impl.config.UploadProperties;
import com.socialpublisher.cloud.impl.upload.RequestFields;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class InstagramRequestValidatorTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final InstagramRequestValidator validator = new InstagramRequestValidator(
            new RequestFields(new UploadProperties(null, null, null, null, null, null, true, null)));

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    private static JsonNode carousel(int items) {
        String list = IntStream.range(0, items).mapToObj(i -> "{\"image_url\":\"https://x.test/" + i + ".jpg\"}")
                .collect(Collectors.joining(","));
        return json("{\"items\":[" + list + "]}");
    }

    @Test
    void validatorBelongsToInstagram() {
        assertThat(validator.platform()).isEqualTo(PlatformType.INSTAGRAM);
    }

    @Test
    void reelNeedsAVideoUrl() {
        assertThatThrownBy(() -> validator.validate(PostType.REEL, json("{}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("video_url");
        assertThatCode(() -> validator.validate(PostType.REEL, json("{\"video_url\":\"https://x.test/r.mp4\"}")))
                .doesNotThrowAnyException();
    }

    @Test
    void reelCoverMustBeHttpsWhenGiven() {
        assertThatThrownBy(() -> validator.validate(PostType.REEL,
                json("{\"video_url\":\"https://x.test/r.mp4\",\"cover_url\":\"http://x.test/c.jpg\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("cover_url");
    }

    @Test
    void imageNeedsAnImageUrl() {
        assertThatThrownBy(() -> validator.validate(PostType.IMAGE, json("{}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("image_url");
        assertThatCode(() -> validator.validate(PostType.IMAGE, json("{\"image_url\":\"https://x.test/i.jpg\"}")))
                .doesNotThrowAnyException();
    }

    @Test
    void storyWithNeitherImageNorVideoIsRejected() {
        assertThatThrownBy(() -> validator.validate(PostType.STORY, json("{}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("exactly one");
    }

    @Test
    void storyWithBothImageAndVideoIsRejected() {
        assertThatThrownBy(() -> validator.validate(PostType.STORY,
                json("{\"image_url\":\"https://x.test/i.jpg\",\"video_url\":\"https://x.test/v.mp4\"}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("exactly one");
    }

    @Test
    void storyWithOneOfImageOrVideoIsAccepted() {
        assertThatCode(() -> validator.validate(PostType.STORY, json("{\"image_url\":\"https://x.test/i.jpg\"}")))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(PostType.STORY, json("{\"video_url\":\"https://x.test/v.mp4\"}")))
                .doesNotThrowAnyException();
    }

    @Test
    void carouselWithOneItemIsRejected() {
        assertThatThrownBy(() -> validator.validate(PostType.CAROUSEL, carousel(1)))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("2 to 20");
    }

    @Test
    void carouselWithTwentyOneItemsIsRejected() {
        assertThatThrownBy(() -> validator.validate(PostType.CAROUSEL, carousel(21)))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("2 to 20");
    }

    @Test
    void carouselWithTwoAndWithTwentyItemsIsAccepted() {
        assertThatCode(() -> validator.validate(PostType.CAROUSEL, carousel(2))).doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(PostType.CAROUSEL, carousel(20))).doesNotThrowAnyException();
    }

    @Test
    void carouselItemNeedsExactlyOneOfImageOrVideoAndNamesTheItem() {
        assertThatThrownBy(() -> validator.validate(PostType.CAROUSEL,
                json("{\"items\":[{\"image_url\":\"https://x.test/a.jpg\"},{}]}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("items[1]");
    }

    @Test
    void postTypesInstagramDoesNotOfferAreRejected() {
        assertThatThrownBy(() -> validator.validate(PostType.TEXT, json("{}")))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("TEXT");
    }
}
