package com.socialpublisher.cloud.api;

import java.util.List;

/** The calls to one platform, made with that platform's app_config. */
public interface PlatformClient {
    List<String> requiredPermissions();

    String authorizationUrl(String state, String redirectUri);

    TokenSet exchangeCode(String code, String redirectUri);

    List<PlatformAccount> accounts(TokenSet tokens);
}
