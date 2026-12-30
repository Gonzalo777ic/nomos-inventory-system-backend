package com.valeerp.collaboration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CollaborationCommentRepository extends JpaRepository<CollaborationComment, Long> {

    List<CollaborationComment> findByEntityTypeAndEntityIdOrderByPostedAtAscIdAsc(CollaborationEntityType entityType,
                                                                                 Long entityId);
}
