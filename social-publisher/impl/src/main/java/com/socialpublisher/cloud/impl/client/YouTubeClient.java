package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public class YouTubeClient extends AbstractPlatformClient {
    public YouTubeClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        super(appConfig, urls, http);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("https://www.googleapis.com/auth/youtube.force-ssl");
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("client_id", appConfig.get("client_id"));
        query.put("redirect_uri", redirectUri);
        query.put("response_type", "code");
        query.put("access_type", "offline");
        query.put("prompt", "consent");
        query.put("scope", appConfig.get("scope"));
        query.put("state", state);
        return url(urls.authorizeUrl(), "/o/oauth2/v2/auth", query).toString();
    }

    @Override
    public TokenSet exchangeCode(String code, String redirectUri) {
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/token", Map.of()), Map.of(
                "grant_type", "authorization_code", "code", code, "redirect_uri", redirectUri,
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret")));
        return new TokenSet(required(token, "access_token"), text(token, "refresh_token"), now,
                expiry(now, token), scopes(text(token, "scope")));
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        JsonNode channels = get(url(urls.apiUrl(), "/youtube/v3/channels", Map.of("part", "snippet", "mine", "true")),
                tokens.accessToken());
        List<PlatformAccount> accounts = new ArrayList<>();
        for (JsonNode channel : channels.path("items")) {
            JsonNode snippet = channel.path("snippet");
            accounts.add(new PlatformAccount(required(channel, "id"), text(snippet, "customUrl"),
                    required(snippet, "title"), text(snippet.path("thumbnails").path("default"), "url"),
                    tokens.scopes()));
        }
        return accounts;
    }
}
