package com.socialpublisher.cloud.api;

import java.util.List;

/** A supported platform. enabled and message are null unless it is registered. */
public record PlatformDescriptor(PlatformType platform, boolean registered, Boolean enabled, String message,
                                 List<String> appConfigKeys, List<PostType> postTypes, List<Operation> operations) {
}
