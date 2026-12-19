package com.socialpublisher.cloud.impl.linkedin;

import static com.socialpublisher.cloud.impl.upload.RequestFields.link;
import static com.socialpublisher.cloud.impl.upload.RequestFields.requireLink;
import static com.socialpublisher.cloud.impl.upload.RequestFields.requireText;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class LinkedInRequestValidator implements RequestValidator {
    @Override
    public PlatformType platform() {
        return PlatformType.LINKEDIN;
    }

    @Override
    public void validate(PostType type, JsonNode request) {
        switch (type) {
            case TEXT -> requireText(request, "commentary");
            case IMAGE -> {
                JsonNode images = request.path("images");
                if (!images.isArray() || images.isEmpty() || images.size() > 20) {
                    throw new InvalidRequestException("'images' must have 1 to 20 entries");
                }
                for (int i = 0; i < images.size(); i++) {
                    if (images.get(i).path("image_url").asString("").isBlank()) {
                        throw new InvalidRequestException("'images[" + i + "].image_url' is required");
                    }
                    link(images.get(i), "image_url");
                }
            }
            case VIDEO -> {
                requireLink(request, "video_url");
                link(request, "thumbnail_url");
                link(request, "captions_url");
            }
            case DOCUMENT -> {
                requireLink(request, "document_url");
                requireText(request, "title");
            }
            case ARTICLE -> {
                JsonNode article = request.path("article");
                if (!article.isObject() || article.path("source").asString("").isBlank()) {
                    throw new InvalidRequestException("'article.source' is required");
                }
                link(article, "thumbnail_url");
            }
            case POLL -> {
                if (!request.path("poll").isObject()) {
                    throw new InvalidRequestException("'poll' is required");
                }
            }
            case RESHARE -> {
                if (request.path("reshareContext").path("parent").asString("").isBlank()) {
                    throw new InvalidRequestException("'reshareContext.parent' is required");
                }
            }
            default -> throw new InvalidRequestException("LinkedIn does not post a " + type);
        }
    }
}
