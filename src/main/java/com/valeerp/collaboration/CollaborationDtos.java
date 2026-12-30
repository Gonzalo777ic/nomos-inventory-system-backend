package com.valeerp.collaboration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class CollaborationDtos {

    private CollaborationDtos() {
    }

    public record CommentRequest(@NotBlank @Size(max = CollaborationComment.TEXT_MAX) String text) {
    }

    public record CommentView(Long id, String text, String author, Instant createdAt) {
        static CommentView of(CollaborationComment comment) {
            return new CommentView(comment.getId(), comment.getText(), comment.getAuthor(), comment.getPostedAt());
        }
    }

    public record AttachmentView(Long id, String fileName, String contentType, long size, String uploadedBy,
                                 Instant uploadedAt) {
        static AttachmentView of(CollaborationAttachment attachment) {
            return new AttachmentView(attachment.getId(), attachment.getFileName(), attachment.getContentType(),
                    attachment.getSize(), attachment.getUploadedBy(), attachment.getUploadedAt());
        }
    }

    public record Download(String fileName, String contentType, byte[] content) {
    }
}
