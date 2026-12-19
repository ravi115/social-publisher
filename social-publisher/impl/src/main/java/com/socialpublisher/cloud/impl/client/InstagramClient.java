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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

/** Facebook Login for Business, Unified login: the person picks an Instagram account of a business portfolio. */
public class InstagramClient extends AbstractPlatformClient {
    private static final Logger log = LoggerFactory.getLogger(InstagramClient.class);

    public InstagramClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        super(appConfig, urls, http);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("instagram_basic", "instagram_content_publish");
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        Map<String, String> query = new LinkedHashMap<>();
        query.put("client_id", appConfig.get("client_id"));
        query.put("config_id", appConfig.get("config_id"));
        query.put("redirect_uri", redirectUri);
        query.put("response_type", "code");
        query.put("state", state);
        return url(urls.authorizeUrl(), "/dialog/oauth", query).toString();
    }

    @Override
    public TokenSet exchangeCode(String code, String redirectUri) {
        Instant now = Instant.now();
        JsonNode token = postForm(url(urls.tokenUrl(), "/" + version() + "/oauth/access_token", Map.of()), Map.of(
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret"),
                "redirect_uri", redirectUri, "code", code));
        return new TokenSet(required(token, "access_token"), null, now, expiry(now, token), List.of());
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        String appToken = appConfig.get("client_id") + "|" + appConfig.get("client_secret");
        JsonNode granted = get(url(urls.apiUrl(), "/" + version() + "/debug_token",
                Map.of("input_token", tokens.accessToken(), "access_token", appToken)), null).path("data");
        List<String> permissions = new ArrayList<>();
        granted.path("scopes").forEach(scope -> permissions.add(scope.asString()));
        log.info("Instagram sign-in: permissions {}", permissions);

        JsonNode found = get(url(urls.apiUrl(), "/" + version() + "/me/assigned_instagram_accounts",
                Map.of("fields", "id,username,name,profile_picture_url")), tokens.accessToken());
        List<PlatformAccount> accounts = new ArrayList<>();
        for (JsonNode account : found.path("data")) {
            String username = text(account, "username");
            String name = text(account, "name");
            accounts.add(new PlatformAccount(required(account, "id"), username,
                    name != null ? name : username != null ? username : required(account, "id"),
                    text(account, "profile_picture_url"), permissions));
        }
        log.info("Instagram sign-in: {} Instagram accounts", accounts.size());
        return accounts;
    }

    private String version() {
        return appConfig.get("api_version");
    }
}
