package com.socialpublisher.cloud.api;

import java.util.List;

/** The calls to one platform, made with that platform's app_config. */
public interface PlatformClient {
    List<String> requiredPermissions();

    String authorizationUrl(String state, String redirectUri);

    TokenSet exchangeCode(String code, String redirectUri);

    List<PlatformAccount> accounts(TokenSet tokens);

    /** A fresh access token from the refresh token; the same tokens when the platform has none to renew. */
    default TokenSet refresh(TokenSet tokens) {
        return tokens;
    }
}
