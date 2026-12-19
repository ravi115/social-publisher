package com.socialpublisher.cloud.impl.youtube;

import com.socialpublisher.cloud.api.youtube.YouTubeStep;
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
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(name = "youtube_upload")
public class YouTubeUploadEntity {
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
    YouTubeStep step;

    @Column(name = "upload_uri", length = 2048)
    String uploadUri;

    @Column(name = "file_size")
    Long fileSize;

    @Column(name = "video_id", length = 32)
    String videoId;

    @Column(name = "permalink", length = 2048)
    String permalink;
}
