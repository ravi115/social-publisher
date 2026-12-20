package com.socialpublisher.cloud.impl.linkedin;

import com.socialpublisher.cloud.api.linkedin.LinkedInStep;
import com.socialpublisher.cloud.impl.upload.UploadEntity;
import com.socialpublisher.cloud.impl.upload.UploadKey;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.Length;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "linkedin_upload")
public class LinkedInUploadEntity {
    @EmbeddedId
    @AttributeOverride(name = "id", column = @Column(name = "upload_id", nullable = false))
    UploadKey key;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
            @JoinColumn(name = "account_id", referencedColumnName = "account_id", insertable = false, updatable = false),
            @JoinColumn(name = "upload_id", referencedColumnName = "id", insertable = false, updatable = false)})
    @OnDelete(action = OnDeleteAction.CASCADE)
    UploadEntity upload;

    @Enumerated(EnumType.STRING)
    @Column(name = "step", nullable = false, length = 16)
    LinkedInStep step;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "files", length = Length.LONG32)
    String files;

    @Column(name = "post_urn", length = 128)
    String postUrn;

    @Column(name = "permalink", length = 2048)
    String permalink;
}
