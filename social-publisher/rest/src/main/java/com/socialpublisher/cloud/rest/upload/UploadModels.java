package com.socialpublisher.cloud.rest.upload;

import com.socialpublisher.cloud.api.PlatformCallException;
import com.socialpublisher.cloud.api.upload.Upload;
import com.socialpublisher.cloud.api.upload.UploadError;
import com.socialpublisher.cloud.api.upload.UploadPage;
import com.socialpublisher.cloud.api.upload.UploadView;
import com.socialpublisher.cloud.rest.base.model.Platform;
import com.socialpublisher.cloud.rest.base.model.PostType;
import com.socialpublisher.cloud.rest.base.model.UploadAccepted;
import com.socialpublisher.cloud.rest.base.model.UploadResponse;
import com.socialpublisher.cloud.rest.base.model.UploadStatus;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Converts between the generated models and the domain types for every upload call. */
public final class UploadModels {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private UploadModels() {
    }

    /** The generated request model back to the caller's JSON, extra fields included. */
    public static JsonNode body(Object model) {
        JsonNode tree = JSON.valueToTree(model);
        withoutNulls(tree);
        return tree;
    }

    /** A field the caller did not send is absent, never null: the platform would read null as a value. */
    private static void withoutNulls(JsonNode node) {
        if (node instanceof tools.jackson.databind.node.ObjectNode object) {
            object.propertyNames().stream().filter(n -> object.get(n).isNull()).toList().forEach(object::remove);
            object.forEach(UploadModels::withoutNulls);
        } else if (node.isArray()) {
            node.forEach(UploadModels::withoutNulls);
        }
    }

    public static ResponseEntity<UploadAccepted> accepted(Upload upload) {
        return ResponseEntity.accepted().body(new UploadAccepted(upload.id(),
                UploadStatus.valueOf(upload.status().name())));
    }

    public static UploadResponse response(UploadView view) {
        Upload u = view.upload();
        UploadResponse response = new UploadResponse(u.id(), Platform.valueOf(u.platform().name()),
                PostType.valueOf(u.postType().name()), UploadStatus.valueOf(u.status().name()), time(u.createdAt()),
                time(u.updatedAt()));
        if (view.result() != null) {
            response.setPostId(empty(view.result().postId()));
            response.setPermalink(empty(view.result().permalink()));
        }
        if (u.error() != null && u.status() != com.socialpublisher.cloud.api.upload.UploadStatus.PUBLISHED) {
            response.setError(error(u.error()));
        }
        return response;
    }

    public static com.socialpublisher.cloud.rest.base.model.UploadPage page(UploadPage page) {
        return new com.socialpublisher.cloud.rest.base.model.UploadPage(
                page.items().stream().map(UploadModels::response).toList(), page.page(), page.size(), page.total());
    }

    private static com.socialpublisher.cloud.rest.base.model.UploadError error(UploadError e) {
        var error = new com.socialpublisher.cloud.rest.base.model.UploadError(
                com.socialpublisher.cloud.rest.base.model.UploadError.SourceEnum.valueOf(e.source().name()),
                e.detail());
        error.setStatus(e.status() == 0 ? null : e.status());
        error.setPlatformError(e.platformError());
        return error;
    }

    private static String empty(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static OffsetDateTime time(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    /** True for the errors that come from a platform's own answer. */
    public static boolean fromPlatform(Throwable t) {
        return t instanceof PlatformCallException;
    }
}
