package com.socialpublisher.cloud.api.upload;

import com.socialpublisher.cloud.api.Account;
import com.socialpublisher.cloud.api.PlatformRegistration;
import com.socialpublisher.cloud.api.TokenSet;

/** What a step needs besides the upload: the account, the platform's registration and the account's token. */
public record UploadContext(Account account, PlatformRegistration registration, TokenSet tokens) {
}
