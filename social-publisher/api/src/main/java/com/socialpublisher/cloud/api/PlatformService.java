package com.socialpublisher.cloud.api;

import java.util.List;
import java.util.Map;

public interface PlatformService {
    PlatformRegistration register(PlatformType platform, Map<String, String> appConfig);

    List<PlatformRegistration> list();

    List<PlatformDescriptor> listSupported();

    PlatformRegistration get(PlatformType platform);

    PlatformRegistration update(PlatformType platform, Map<String, String> appConfig);

    PlatformRegistration setStatus(PlatformType platform, boolean enabled, String message);

    void delete(PlatformType platform);
}
