package com.socialpublisher.cloud.impl.youtube;

import static com.socialpublisher.cloud.impl.upload.RequestFields.link;
import static com.socialpublisher.cloud.impl.upload.RequestFields.requireLink;

import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class YouTubeRequestValidator implements RequestValidator {
    @Override
    public PlatformType platform() {
        return PlatformType.YOUTUBE;
    }

    @Override
    public void validate(PostType type, JsonNode request) {
        if (type != PostType.VIDEO) {
            throw new InvalidRequestException("YouTube does not post a " + type);
        }
        requireLink(request, "video_url");
        link(request, "thumbnail_url");
    }
}
