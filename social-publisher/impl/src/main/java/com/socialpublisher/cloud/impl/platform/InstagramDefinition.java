package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.Operation;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class InstagramDefinition implements PlatformDefinition {
    @Override
    public PlatformType platform() {
        return PlatformType.INSTAGRAM;
    }

    @Override
    public List<String> appConfigKeys() {
        return List.of("client_id", "client_secret", "config_id", "api_version");
    }

    @Override
    public List<PostType> postTypes() {
        return List.of(PostType.IMAGE, PostType.REEL, PostType.CAROUSEL, PostType.STORY);
    }

    @Override
    public List<Operation> operations() {
        return List.of(Operation.PUBLISH, Operation.GET, Operation.LIST);
    }
}
