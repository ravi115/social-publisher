package com.socialpublisher.cloud.api;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface PlatformService {
    PlatformRegistration register(PlatformType platform, Map<String, String> appConfig);

    List<PlatformRegistration> list();

    List<PlatformDescriptor> listSupported();

    PlatformRegistration get(UUID id);

    PlatformRegistration getByName(PlatformType platform);

    PlatformRegistration update(UUID id, Map<String, String> appConfig);

    PlatformRegistration setStatus(UUID id, boolean enabled, String message);

    void delete(UUID id);
}
