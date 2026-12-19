package com.socialpublisher.cloud.api.linkedin;

import java.util.List;

/** A video ready to receive its parts, with optional addresses for a cover and captions. */
public record VideoTarget(String urn, String uploadToken, List<Part> parts, String thumbnailUrl, String captionsUrl) {
}
