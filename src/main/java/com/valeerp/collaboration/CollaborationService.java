package com.valeerp.collaboration;

import com.valeerp.collaboration.CollaborationDtos.AttachmentView;
import com.valeerp.collaboration.CollaborationDtos.CommentView;
import com.valeerp.collaboration.CollaborationDtos.Download;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.company.CompanyScopedEntity;
import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.security.IdentityAccess;
import com.valeerp.kernel.security.IdentityAccessClient;
import com.valeerp.kernel.security.PermissionGuard;
import com.valeerp.procurement.VendorBillRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Service
public class CollaborationService {

    private final CollaborationCommentRepository comments;
    private final CollaborationAttachmentRepository attachments;
    private final AttachmentContentRepository contents;
    private final AttachmentPolicy policy;
    private final PurchaseOrderRepository orders;
    private final VendorBillRepository bills;
    private final PermissionGuard permissions;
    private final IdentityAccessClient identity;
    private final Clock clock;

    public CollaborationService(CollaborationCommentRepository comments, CollaborationAttachmentRepository attachments,
                                AttachmentContentRepository contents, AttachmentPolicy policy,
                                PurchaseOrderRepository orders, VendorBillRepository bills,
                                PermissionGuard permissions, IdentityAccessClient identity, Clock clock) {
        this.comments = comments;
        this.attachments = attachments;
        this.contents = contents;
        this.policy = policy;
        this.orders = orders;
        this.bills = bills;
        this.permissions = permissions;
        this.identity = identity;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CommentView> comments(CollaborationEntityType type, Long entityId) {
        requireTarget(type, entityId);
        return comments.findByEntityTypeAndEntityIdOrderByPostedAtAscIdAsc(type, entityId).stream()
                .map(CommentView::of).toList();
    }

    @Transactional
    public CommentView comment(CollaborationEntityType type, Long entityId, String text) {
        requireTarget(type, entityId);
        CollaborationComment comment = CollaborationComment.post(type, entityId, text, author(), clock.instant());
        return CommentView.of(comments.save(comment));
    }

    @Transactional
    public void retireComment(Long id) {
        CollaborationComment comment = scoped(comments.findById(id), "Comentario no encontrado");
        permissions.require(comment.getEntityType().readPermission());
        comment.retire(Actors.current(), clock.instant());
        comments.save(comment);
    }

    @Transactional(readOnly = true)
    public List<AttachmentView> attachments(CollaborationEntityType type, Long entityId) {
        requireTarget(type, entityId);
        return attachments.findByEntityTypeAndEntityIdOrderByUploadedAtAscIdAsc(type, entityId).stream()
                .map(AttachmentView::of).toList();
    }

    @Transactional
    public AttachmentView attach(CollaborationEntityType type, Long entityId, MultipartFile file) {
        requireTarget(type, entityId);
        String contentType = policy.accept(file);
        byte[] bytes = policy.read(file);
        CollaborationAttachment attachment = attachments.save(CollaborationAttachment.upload(type, entityId,
                file.getOriginalFilename(), contentType, bytes.length, author(), clock.instant()));
        contents.save(AttachmentContent.of(attachment.getId(), bytes));
        return AttachmentView.of(attachment);
    }

    @Transactional(readOnly = true)
    public Download download(Long id) {
        CollaborationAttachment attachment = scoped(attachments.findById(id), "Adjunto no encontrado");
        permissions.require(attachment.getEntityType().readPermission());
        AttachmentContent content = scoped(contents.findByAttachmentId(id), "Adjunto no encontrado");
        return new Download(attachment.getFileName(), attachment.getContentType(), content.getContent());
    }

    @Transactional
    public void retireAttachment(Long id) {
        CollaborationAttachment attachment = scoped(attachments.findById(id), "Adjunto no encontrado");
        permissions.require(attachment.getEntityType().readPermission());
        attachment.retire(Actors.current(), clock.instant());
        attachments.save(attachment);
    }

    private void requireTarget(CollaborationEntityType type, Long entityId) {
        permissions.require(type.readPermission());
        switch (type) {
            case PURCHASE_ORDER -> scoped(orders.findById(entityId), "Orden de compra no encontrada");
            case VENDOR_BILL -> scoped(bills.findById(entityId), "Factura de proveedor no encontrada");
        }
    }

    private String author() {
        return identity.accessOf(SecurityContextHolder.getContext().getAuthentication())
                .map(IdentityAccess::username)
                .filter(name -> !name.isBlank())
                .orElseGet(Actors::current);
    }

    private static <T extends CompanyScopedEntity> T scoped(Optional<T> found, String missing) {
        return found.filter(entity -> CompanyContext.current().equals(entity.getCompanyId()))
                .orElseThrow(() -> ApiException.notFound(missing));
    }
}
