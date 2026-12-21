package com.socialpublisher.cloud.rest;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformDescriptor;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.rest.base.model.AccountResponse;
import com.socialpublisher.cloud.rest.base.model.Operation;
import com.socialpublisher.cloud.rest.base.model.Platform;
import com.socialpublisher.cloud.rest.base.model.PlatformResponse;
import com.socialpublisher.cloud.rest.base.model.PostType;
import com.socialpublisher.cloud.rest.base.model.SupportedPlatform;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Converts between generated models and domain types. */
public final class Models {
    private Models() {
    }

    static PlatformType type(Platform platform) {
        return platform == null ? null : PlatformType.valueOf(platform.name());
    }

    static PlatformResponse platform(PlatformRegistration r) {
        PlatformResponse response = new PlatformResponse();
        response.setId(r.id());
        response.setPlatform(Platform.valueOf(r.platform().name()));
        response.setCallbackUrl(r.callbackUrl());
        response.setEnabled(r.enabled());
        response.setMessage(r.statusMessage());
        response.setAppConfig(r.appConfig());
        response.setCreatedAt(time(r.createdAt()));
        response.setUpdatedAt(time(r.updatedAt()));
        return response;
    }

    static SupportedPlatform supported(PlatformDescriptor d) {
        SupportedPlatform response = new SupportedPlatform();
        response.setPlatform(Platform.valueOf(d.platform().name()));
        response.setRegistered(d.registered());
        response.setEnabled(d.enabled());
        response.setMessage(d.message());
        var keys = new java.util.LinkedHashMap<String, String>();
        d.appConfigKeys().forEach(key -> keys.put(key, ""));
        response.setAppConfig(keys);
        response.setPostTypes(d.postTypes().stream().map(t -> PostType.valueOf(t.name())).toList());
        response.setOperations(d.operations().stream().map(o -> Operation.valueOf(o.name())).toList());
        return response;
    }

    public static AccountResponse account(Account a) {
        AccountResponse response = new AccountResponse();
        response.setId(a.id());
        response.setPlatform(Platform.valueOf(a.platform().name()));
        response.setExternalId(a.externalId());
        response.setUsername(a.username());
        response.setDisplayName(a.displayName());
        response.setPictureUrl(a.pictureUrl());
        response.setScopes(a.scopes());
        response.setTokenIssuedAt(time(a.tokenIssuedAt()));
        response.setExpiresAt(time(a.expiresAt()));
        response.setStatus(AccountResponse.StatusEnum.valueOf(a.status().name()));
        response.setCreatedAt(time(a.createdAt()));
        response.setUpdatedAt(time(a.updatedAt()));
        return response;
    }

    private static OffsetDateTime time(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }
}
