package com.valeerp.catalog.repository;

import com.valeerp.catalog.model.ProductAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductAttachmentRepository extends JpaRepository<ProductAttachment, Long> {

    List<ProductAttachment> findByProductIdOrderByLabelAsc(Long productId);
}
