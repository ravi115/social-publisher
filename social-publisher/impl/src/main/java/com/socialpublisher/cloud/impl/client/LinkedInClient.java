package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public class LinkedInClient extends AbstractPlatformClient {
    public LinkedInClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        super(appConfig, urls, http);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("openid", "profile", "w_member_social");
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("response_type", "code");
        query.put("client_id", appConfig.get("client_id"));
        query.put("redirect_uri", redirectUri);
        query.put("scope", appConfig.get("scope"));
        query.put("state", state);
        return url(urls.authorizeUrl(), "/oauth/v2/authorization", query).toString();
    }

    @Override
    public TokenSet exchangeCode(String code, String redirectUri) {
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/oauth/v2/accessToken", Map.of()), Map.of(
                "grant_type", "authorization_code", "code", code, "redirect_uri", redirectUri,
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret")));
        return new TokenSet(required(token, "access_token"), text(token, "refresh_token"), now,
                expiry(now, token), scopes(text(token, "scope")));
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        JsonNode user = get(url(urls.apiUrl(), "/v2/userinfo", Map.of()), tokens.accessToken());
        return List.of(new PlatformAccount(required(user, "sub"), null, required(user, "name"),
                text(user, "picture"), tokens.scopes()));
    }
}
