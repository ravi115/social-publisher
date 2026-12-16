package com.socialpublisher.cloud.api;

import java.util.List;

/** An account as the platform describes it, with the permissions the user granted. */
public record PlatformAccount(String externalId, String username, String displayName, String pictureUrl,
                              List<String> scopes) {
}
