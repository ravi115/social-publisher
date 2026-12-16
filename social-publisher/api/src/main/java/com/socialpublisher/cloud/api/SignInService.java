package com.socialpublisher.cloud.api;

public interface SignInService {
    SignInStart start(PlatformType platform);

    SignInResult complete(PlatformType platform, String code, String state, String error, String cookieState);
}
