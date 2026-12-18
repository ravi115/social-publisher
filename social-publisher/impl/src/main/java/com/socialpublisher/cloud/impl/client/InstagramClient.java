package com.socialpublisher.cloud.impl.client;

import com.socialpublisher.cloud.api.PlatformAccount;
import com.socialpublisher.cloud.api.PlatformUrls;
import com.socialpublisher.cloud.api.TokenSet;
import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.client.RestClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

/** Facebook Login for Business with a user access token: the permissions come from the login configuration (config_id). */
public class InstagramClient extends AbstractPlatformClient {
    /** A safety bound on the result pages of one sign-in. */
    private static final int MAX_PAGES = 50;
    private static final Logger log = LoggerFactory.getLogger(InstagramClient.class);

    public InstagramClient(Map<String, String> appConfig, PlatformUrls urls, RestClient http) {
        super(appConfig, urls, http);
    }

    @Override
    public List<String> requiredPermissions() {
        return List.of("instagram_basic", "instagram_content_publish", "pages_show_list", "pages_read_engagement");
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
        URI tokenUrl = url(urls.tokenUrl(), "/" + version() + "/oauth/access_token", Map.of());
        JsonNode shortLived = postForm(tokenUrl, Map.of(
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret"),
                "redirect_uri", redirectUri, "code", code));
        JsonNode longLived = postForm(tokenUrl, Map.of(
                "grant_type", "fb_exchange_token",
                "client_id", appConfig.get("client_id"), "client_secret", appConfig.get("client_secret"),
                "fb_exchange_token", required(shortLived, "access_token")));
        Instant now = Instant.now();
        return new TokenSet(required(longLived, "access_token"), null, now, expiry(now, longLived), List.of());
    }

    @Override
    public List<PlatformAccount> accounts(TokenSet tokens) {
        String appToken = appConfig.get("client_id") + "|" + appConfig.get("client_secret");
        JsonNode granted = get(url(urls.apiUrl(), "/" + version() + "/debug_token",
                Map.of("input_token", tokens.accessToken(), "access_token", appToken)), null).path("data");
        List<String> permissions = new ArrayList<>();
        granted.path("scopes").forEach(scope -> permissions.add(scope.asString()));
        List<String> targets = new ArrayList<>();
        granted.path("granular_scopes").forEach(g -> targets.add(g.path("scope").asString() + "=" + g.path("target_ids").size()));
        log.info("Instagram sign-in: permissions {}, assets chosen per permission {}", permissions, targets);

        Map<String, PlatformAccount> accounts = new LinkedHashMap<>();
        int facebookPages = 0;
        String after = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            Map<String, String> query = new LinkedHashMap<>();
            query.put("fields", "instagram_business_account{id,username,name,profile_picture_url}");
            query.put("limit", "100");
            if (after != null) {
                query.put("after", after);
            }
            JsonNode pages = get(url(urls.apiUrl(), "/" + version() + "/me/accounts", query), tokens.accessToken());
            for (JsonNode facebookPage : pages.path("data")) {
                facebookPages++;
                JsonNode account = facebookPage.path("instagram_business_account");
                if (account.isMissingNode() || account.isNull()) {
                    continue;
                }
                String id = required(account, "id");
                String username = text(account, "username");
                String name = text(account, "name");
                accounts.putIfAbsent(id, new PlatformAccount(id, username, name != null ? name : username != null ? username : id,
                        text(account, "profile_picture_url"), permissions));
            }
            JsonNode paging = pages.path("paging");
            after = paging.path("next").isMissingNode() ? null : text(paging.path("cursors"), "after");
            if (after == null) {
                break;
            }
        }
        log.info("Instagram sign-in: {} Facebook Pages, {} with an Instagram account", facebookPages, accounts.size());
        return List.copyOf(accounts.values());
    }

    private String version() {
        return appConfig.get("api_version");
    }
}
