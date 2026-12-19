package com.socialpublisher.cloud.impl.upload;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** The primary key of every upload table: the account and the upload. No lookup is ever by the upload ID alone. */
@Embeddable
public record UploadKey(@Column(name = "account_id", nullable = false) UUID accountId,
                        @Column(name = "id", nullable = false) UUID id) implements Serializable {
}
