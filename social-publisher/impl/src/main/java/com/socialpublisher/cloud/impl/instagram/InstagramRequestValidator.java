package com.socialpublisher.cloud.impl.instagram;

import static com.socialpublisher.cloud.impl.upload.RequestFields.exactlyOne;
import static com.socialpublisher.cloud.impl.upload.RequestFields.link;
import static com.socialpublisher.cloud.impl.upload.RequestFields.requireLink;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class InstagramRequestValidator implements RequestValidator {
    @Override
    public PlatformType platform() {
        return PlatformType.INSTAGRAM;
    }

    @Override
    public void validate(PostType type, JsonNode request) {
        switch (type) {
            case REEL -> {
                requireLink(request, "video_url");
                link(request, "cover_url");
            }
            case IMAGE -> requireLink(request, "image_url");
            case STORY -> exactlyOne(request, "", "image_url", "video_url");
            case CAROUSEL -> {
                JsonNode items = request.path("items");
                if (!items.isArray() || items.size() < 2 || items.size() > 20) {
                    throw new InvalidRequestException("'items' must have 2 to 20 entries");
                }
                for (int i = 0; i < items.size(); i++) {
                    exactlyOne(items.get(i), "items[" + i + "]: ", "image_url", "video_url");
                }
            }
            default -> throw new InvalidRequestException("Instagram does not post a " + type);
        }
    }
}
