package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.Operation;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class YouTubeDefinition implements PlatformDefinition {
    @Override
    public PlatformType platform() {
        return PlatformType.YOUTUBE;
    }

    @Override
    public List<String> appConfigKeys() {
        return List.of("client_id", "client_secret", "scope");
    }

    @Override
    public List<PostType> postTypes() {
        return List.of(PostType.VIDEO);
    }

    @Override
    public List<Operation> operations() {
        return List.of(Operation.PUBLISH, Operation.GET, Operation.LIST, Operation.CHANGE, Operation.DELETE);
    }
}
