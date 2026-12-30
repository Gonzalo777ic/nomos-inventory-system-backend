package com.valeerp.collaboration;

import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import java.time.Instant;

@Entity
@SQLRestriction("deleted_at IS NULL")
@Table(name = "collaboration_attachments", indexes = @Index(name = "ix_collaboration_attachments_target",
        columnList = "entity_type, entity_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CollaborationAttachment extends SoftDeletable {

    static final int FILE_NAME_MAX = 255;
    static final int CONTENT_TYPE_MAX = 120;
    private static final String FALLBACK_NAME = "adjunto";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private CollaborationEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "file_name", nullable = false, length = FILE_NAME_MAX)
    private String fileName;

    @Column(name = "content_type", nullable = false, length = CONTENT_TYPE_MAX)
    private String contentType;

    @Column(name = "size_bytes", nullable = false)
    private long size;

    @Column(name = "uploaded_by", nullable = false, length = 180)
    private String uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private Instant uploadedAt;

    public static CollaborationAttachment upload(CollaborationEntityType entityType, Long entityId, String fileName,
                                                 String contentType, long size, String uploadedBy, Instant when) {
        CollaborationAttachment attachment = new CollaborationAttachment();
        attachment.entityType = entityType;
        attachment.entityId = entityId;
        attachment.fileName = cleanName(fileName);
        attachment.contentType = contentType;
        attachment.size = size;
        attachment.uploadedBy = uploadedBy;
        attachment.uploadedAt = when;
        return attachment;
    }

    private static String cleanName(String raw) {
        if (raw == null) {
            return FALLBACK_NAME;
        }
        String name = raw.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").trim();
        if (name.isEmpty()) {
            return FALLBACK_NAME;
        }
        return name.length() > FILE_NAME_MAX ? name.substring(name.length() - FILE_NAME_MAX) : name;
    }
}
