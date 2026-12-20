package com.socialpublisher.cloud.impl.linkedin;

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

class LinkedInRequestValidatorTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final LinkedInRequestValidator validator = new LinkedInRequestValidator(
            new RequestFields(new UploadProperties(null, null, null, null, null, null, true, null)));

    private static JsonNode json(String text) {
        return JSON.readTree(text);
    }

    private static JsonNode images(int count) {
        String list = IntStream.range(0, count).mapToObj(i -> "{\"image_url\":\"https://x.test/" + i + ".png\"}")
                .collect(Collectors.joining(","));
        return json("{\"images\":[" + list + "]}");
    }

    private void rejects(PostType type, String body, String field) {
        assertThatThrownBy(() -> validator.validate(type, json(body)))
                .as("%s %s", type, body).isInstanceOf(InvalidRequestException.class).hasMessageContaining(field);
    }

    private void accepts(PostType type, String body) {
        assertThatCode(() -> validator.validate(type, json(body))).as("%s %s", type, body).doesNotThrowAnyException();
    }

    @Test
    void validatorBelongsToLinkedIn() {
        assertThat(validator.platform()).isEqualTo(PlatformType.LINKEDIN);
    }

    @Test
    void textNeedsCommentary() {
        rejects(PostType.TEXT, "{}", "commentary");
        rejects(PostType.TEXT, "{\"commentary\":\" \"}", "commentary");
        accepts(PostType.TEXT, "{\"commentary\":\"hello\"}");
    }

    @Test
    void imageNeedsOneToTwentyImages() {
        rejects(PostType.IMAGE, "{}", "images");
        rejects(PostType.IMAGE, "{\"images\":[]}", "images");
        assertThatThrownBy(() -> validator.validate(PostType.IMAGE, images(21)))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("1 to 20");
        assertThatCode(() -> validator.validate(PostType.IMAGE, images(1))).doesNotThrowAnyException();
        assertThatCode(() -> validator.validate(PostType.IMAGE, images(20))).doesNotThrowAnyException();
    }

    @Test
    void everyImageNeedsAnHttpsLink() {
        rejects(PostType.IMAGE, "{\"images\":[{\"image_url\":\"https://x.test/a.png\"},{}]}", "images[1].image_url");
        rejects(PostType.IMAGE, "{\"images\":[{\"image_url\":\"http://x.test/a.png\"}]}", "image_url");
    }

    @Test
    void videoNeedsAnHttpsVideoUrlAndAnyOptionalFileLinkMustBeHttpsToo() {
        rejects(PostType.VIDEO, "{}", "video_url");
        rejects(PostType.VIDEO, "{\"video_url\":\"http://x.test/v.mp4\"}", "video_url");
        rejects(PostType.VIDEO, "{\"video_url\":\"https://x.test/v.mp4\",\"thumbnail_url\":\"http://x.test/t.png\"}",
                "thumbnail_url");
        rejects(PostType.VIDEO, "{\"video_url\":\"https://x.test/v.mp4\",\"captions_url\":\"http://x.test/c.srt\"}",
                "captions_url");
        accepts(PostType.VIDEO, "{\"video_url\":\"https://x.test/v.mp4\"}");
    }

    @Test
    void documentNeedsAnHttpsDocumentUrlAndATitle() {
        rejects(PostType.DOCUMENT, "{\"title\":\"t\"}", "document_url");
        rejects(PostType.DOCUMENT, "{\"document_url\":\"https://x.test/d.pdf\"}", "title");
        rejects(PostType.DOCUMENT, "{\"document_url\":\"http://x.test/d.pdf\",\"title\":\"t\"}", "document_url");
        accepts(PostType.DOCUMENT, "{\"document_url\":\"https://x.test/d.pdf\",\"title\":\"t\"}");
    }

    @Test
    void articleNeedsASourceAndAnyThumbnailMustBeHttps() {
        rejects(PostType.ARTICLE, "{}", "article.source");
        rejects(PostType.ARTICLE, "{\"article\":{}}", "article.source");
        rejects(PostType.ARTICLE, "{\"article\":{\"source\":\"https://x.test/a\",\"thumbnail_url\":\"http://x/t.png\"}}",
                "thumbnail_url");
        accepts(PostType.ARTICLE, "{\"article\":{\"source\":\"https://x.test/a\"}}");
    }

    @Test
    void pollNeedsAPollObject() {
        rejects(PostType.POLL, "{}", "poll");
        rejects(PostType.POLL, "{\"poll\":\"yes\"}", "poll");
        accepts(PostType.POLL, "{\"poll\":{\"question\":\"q\"}}");
    }

    @Test
    void reshareNeedsAParent() {
        rejects(PostType.RESHARE, "{}", "reshareContext.parent");
        rejects(PostType.RESHARE, "{\"reshareContext\":{}}", "reshareContext.parent");
        accepts(PostType.RESHARE, "{\"reshareContext\":{\"parent\":\"urn:li:share:1\"}}");
    }

    @Test
    void postTypesLinkedInDoesNotOfferAreRejected() {
        rejects(PostType.REEL, "{}", "REEL");
        rejects(PostType.CAROUSEL, "{}", "CAROUSEL");
        rejects(PostType.STORY, "{}", "STORY");
    }
}
