package com.socialpublisher.cloud.rest.upload;

import com.socialpublisher.cloud.api.PlatformType;
import com.socialpublisher.cloud.api.PostType;
import com.socialpublisher.cloud.api.upload.UploadFilter;
import com.socialpublisher.cloud.api.upload.UploadService;
import com.socialpublisher.cloud.rest.base.api.UploadApi;
import com.socialpublisher.cloud.rest.base.model.Platform;
import com.socialpublisher.cloud.rest.base.model.UploadPage;
import com.socialpublisher.cloud.rest.base.model.UploadResponse;
import com.socialpublisher.cloud.rest.base.model.UploadStatus;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UploadController implements UploadApi {
    private final UploadService uploads;

    public UploadController(UploadService uploads) {
        this.uploads = uploads;
    }

    @Override
    public ResponseEntity<UploadResponse> getUpload(UUID id, UUID uploadId) {
        return ResponseEntity.ok(UploadModels.response(uploads.get(id, uploadId)));
    }

    @Override
    public ResponseEntity<UploadPage> listUploads(UUID id, UploadStatus status, Platform platform,
            com.socialpublisher.cloud.rest.base.model.PostType postType, Integer page, Integer size) {
        UploadFilter filter = new UploadFilter(
                status == null ? null : com.socialpublisher.cloud.api.upload.UploadStatus.valueOf(status.name()),
                platform == null ? null : PlatformType.valueOf(platform.name()),
                postType == null ? null : PostType.valueOf(postType.name()));
        return ResponseEntity.ok(UploadModels.page(uploads.list(id, filter, page, size)));
    }
}
