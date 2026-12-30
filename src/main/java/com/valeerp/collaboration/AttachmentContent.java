package com.valeerp.collaboration;

import com.valeerp.kernel.company.CompanyScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Contenido binario de un adjunto, separado de sus metadatos. */
@Entity
@Table(name = "collaboration_attachment_contents")
public class AttachmentContent extends CompanyScopedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attachment_id", nullable = false, unique = true)
    private Long attachmentId;

    @Column(nullable = false, columnDefinition = "bytea")
    private byte[] content;

    protected AttachmentContent() {
    }

    public static AttachmentContent of(Long attachmentId, byte[] content) {
        AttachmentContent stored = new AttachmentContent();
        stored.attachmentId = attachmentId;
        stored.content = content;
        return stored;
    }

    @Override
    public Long getId() {
        return id;
    }

    public byte[] getContent() {
        return content;
    }
}
