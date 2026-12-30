package com.valeerp.collaboration;

import com.valeerp.kernel.DomainException;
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
@Table(name = "collaboration_comments", indexes = @Index(name = "ix_collaboration_comments_target",
        columnList = "entity_type, entity_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CollaborationComment extends SoftDeletable {

    public static final int TEXT_MAX = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false, length = 32)
    private CollaborationEntityType entityType;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(nullable = false, length = TEXT_MAX)
    private String text;

    @Column(nullable = false, length = 180)
    private String author;

    @Column(name = "posted_at", nullable = false)
    private Instant postedAt;

    public static CollaborationComment post(CollaborationEntityType entityType, Long entityId, String text,
                                            String author, Instant when) {
        if (text == null || text.isBlank()) {
            throw new DomainException("El comentario no puede estar vacío");
        }
        String clean = text.trim();
        if (clean.length() > TEXT_MAX) {
            throw new DomainException("El comentario excede " + TEXT_MAX + " caracteres");
        }
        CollaborationComment comment = new CollaborationComment();
        comment.entityType = entityType;
        comment.entityId = entityId;
        comment.text = clean;
        comment.author = author;
        comment.postedAt = when;
        return comment;
    }
}
