package com.socialpublisher.cloud.impl.instagram;

import com.socialpublisher.cloud.impl.upload.UploadEntity;
import com.socialpublisher.cloud.impl.upload.UploadKey;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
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
@Table(name = "instagram_upload")
public class InstagramUploadEntity {
    @EmbeddedId
    @AttributeOverride(name = "id", column = @Column(name = "upload_id", nullable = false))
    UploadKey key;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns({
            @JoinColumn(name = "account_id", referencedColumnName = "account_id", insertable = false, updatable = false),
            @JoinColumn(name = "upload_id", referencedColumnName = "id", insertable = false, updatable = false)})
    @OnDelete(action = OnDeleteAction.CASCADE)
    UploadEntity upload;

    @Column(name = "container_id", length = 64)
    String containerId;

    @JdbcTypeCode(SqlTypes.LONG32VARCHAR)
    @Column(name = "item_container_ids", length = Length.LONG32)
    String itemContainerIds;

    @Column(name = "media_id", length = 64)
    String mediaId;

    @Column(name = "permalink", length = 2048)
    String permalink;
}
