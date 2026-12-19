package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.Operation;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class LinkedInDefinition implements PlatformDefinition {
    @Override
    public PlatformType platform() {
        return PlatformType.LINKEDIN;
    }

    @Override
    public List<String> appConfigKeys() {
        return List.of("client_id", "client_secret", "scope", "Linkedin-Version", "X-Restli-Protocol-Version");
    }

    @Override
    public List<PostType> postTypes() {
        return List.of(PostType.TEXT, PostType.IMAGE, PostType.VIDEO, PostType.DOCUMENT, PostType.ARTICLE,
                PostType.POLL, PostType.RESHARE);
    }

    @Override
    public List<Operation> operations() {
        return List.of(Operation.PUBLISH, Operation.GET, Operation.CHANGE, Operation.DELETE);
    }
}
