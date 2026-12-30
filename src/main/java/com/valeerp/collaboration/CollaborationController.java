package com.valeerp.collaboration;

import com.valeerp.collaboration.CollaborationDtos.AttachmentView;
import com.valeerp.collaboration.CollaborationDtos.CommentRequest;
import com.valeerp.collaboration.CollaborationDtos.CommentView;
import com.valeerp.collaboration.CollaborationDtos.Download;
import com.valeerp.kernel.security.RequiresPermission;
import com.valeerp.kernel.security.WritePermission;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/collaboration")
public class CollaborationController {

    private final CollaborationService service;

    public CollaborationController(CollaborationService service) {
        this.service = service;
    }

    @GetMapping("/{entityType}/{entityId}/comments")
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_READ)
    public List<CommentView> comments(@PathVariable String entityType, @PathVariable Long entityId) {
        return service.comments(CollaborationEntityType.of(entityType), entityId);
    }

    @PostMapping("/{entityType}/{entityId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_CREATE)
    public CommentView comment(@PathVariable String entityType, @PathVariable Long entityId,
                               @Valid @RequestBody CommentRequest request) {
        return service.comment(CollaborationEntityType.of(entityType), entityId, request.text());
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_UNLINK)
    public void retireComment(@PathVariable Long id) {
        service.retireComment(id);
    }

    @GetMapping("/{entityType}/{entityId}/attachments")
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_READ)
    public List<AttachmentView> attachments(@PathVariable String entityType, @PathVariable Long entityId) {
        return service.attachments(CollaborationEntityType.of(entityType), entityId);
    }

    @PostMapping(path = "/{entityType}/{entityId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_CREATE)
    public AttachmentView attach(@PathVariable String entityType, @PathVariable Long entityId,
                                 @RequestParam("file") MultipartFile file) {
        return service.attach(CollaborationEntityType.of(entityType), entityId, file);
    }

    @GetMapping("/attachments/{id}/content")
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_READ)
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        Download download = service.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .contentLength(download.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(download.fileName(), StandardCharsets.UTF_8).build().toString())
                .body(download.content());
    }

    @DeleteMapping("/attachments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @RequiresPermission(WritePermission.PURCHASE_COLLABORATION_UNLINK)
    public void retireAttachment(@PathVariable Long id) {
        service.retireAttachment(id);
    }
}
