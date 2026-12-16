package com.socialpublisher.cloud.impl.platform;

import com.socialpublisher.cloud.api.Operation;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import java.util.List;

/** What a platform needs and offers. */
public interface PlatformDefinition {
    PlatformType platform();

    List<String> appConfigKeys();

    List<PostType> postTypes();

    List<Operation> operations();
}
