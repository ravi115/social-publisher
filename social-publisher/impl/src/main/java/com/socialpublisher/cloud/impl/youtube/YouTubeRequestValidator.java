package com.socialpublisher.cloud.impl.youtube;


import com.socialpublisher.cloud.api.InvalidRequestException;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.RequestValidator;
import com.socialpublisher.cloud.impl.upload.RequestFields;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

@Component
public class YouTubeRequestValidator implements RequestValidator {
    private final RequestFields fields;

    public YouTubeRequestValidator(RequestFields fields) {
        this.fields = fields;
    }

    @Override
    public PlatformType platform() {
        return PlatformType.YOUTUBE;
    }

    @Override
    public void validate(PostType type, JsonNode request) {
        if (type != PostType.VIDEO) {
            throw new InvalidRequestException("YouTube does not post a " + type);
        }
        fields.requireLink(request, "video_url");
        fields.link(request, "thumbnail_url");
    }
}
