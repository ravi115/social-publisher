package com.socialpublisher.cloud.api.linkedin;

import com.socialpublisher.cloud.api.upload.PlatformUploadData;
import java.util.List;
import java.util.UUID;

public record LinkedInUploadData(UUID accountId, UUID uploadId, LinkedInStep step, List<UploadFile> files,
                                 String postUrn, String permalink) implements PlatformUploadData {
    public static LinkedInUploadData empty(UUID accountId, UUID uploadId) {
        return new LinkedInUploadData(accountId, uploadId, LinkedInStep.FILES, List.of(), null, null);
    }

    public LinkedInUploadData with(LinkedInStep step) {
        return new LinkedInUploadData(accountId, uploadId, step, files, postUrn, permalink);
    }

    public LinkedInUploadData with(List<UploadFile> files) {
        return new LinkedInUploadData(accountId, uploadId, step, files, postUrn, permalink);
    }

    public LinkedInUploadData posted(String postUrn, String permalink) {
        return new LinkedInUploadData(accountId, uploadId, step, files, postUrn, permalink);
    }

    @Override
    public String postId() {
        return postUrn;
    }
}
