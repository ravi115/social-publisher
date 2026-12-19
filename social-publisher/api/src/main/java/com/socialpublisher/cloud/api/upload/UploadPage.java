package com.socialpublisher.cloud.api.upload;

import java.util.List;

public record UploadPage(List<UploadView> items, int page, int size, long total) {
}
