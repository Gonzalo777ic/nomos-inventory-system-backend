package com.valeerp.collaboration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollaborationAttachmentRepository extends JpaRepository<CollaborationAttachment, Long> {

    List<CollaborationAttachment> findByEntityTypeAndEntityIdOrderByUploadedAtAscIdAsc(
            CollaborationEntityType entityType, Long entityId);
}
