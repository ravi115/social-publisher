package com.socialpublisher.cloud.api;

import java.net.URI;

public record PlatformUrls(URI authorizeUrl, URI tokenUrl, URI apiUrl) {
}
