package com.valeerp.catalog.browse;

import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.CatalogProductService;
import com.valeerp.catalog.browse.CatalogPageRepository.Criteria;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.repository.ProductVariantCount;
import com.valeerp.catalog.repository.ProductVariantRepository;
import com.valeerp.kernel.paging.PageQuery;
import com.valeerp.kernel.paging.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Listado paginado del catálogo. Imágenes y variantes se cargan por lote. */
@Service
@Transactional(readOnly = true)
public class CatalogPageService {

    private final CatalogPageRepository repository;
    private final ProductVariantRepository variants;
    private final CatalogProductService catalog;
    private final PageQuery pageQuery;

    public CatalogPageService(CatalogPageRepository repository, ProductVariantRepository variants,
                              CatalogProductService catalog, PageQuery pageQuery) {
        this.repository = repository;
        this.variants = variants;
        this.catalog = catalog;
        this.pageQuery = pageQuery;
    }

    public PageResponse<CatalogPageItem> page(Integer page, Integer size, String sort, Criteria criteria) {
        Pageable pageable = pageQuery.of(page, size, sort, CatalogPageRepository.SORT, Sort.by("name"));
        Page<Product> found = repository.page(criteria, pageable);
        List<Product> products = found.getContent();
        Map<Long, ProductResponse> responses = catalog.toResponses(products);
        Map<Long, Long> counts = products.isEmpty() ? Map.of()
                : variants.countByProductIds(products.stream().map(Product::getId).toList()).stream()
                .collect(Collectors.toMap(ProductVariantCount::productId, ProductVariantCount::total));
        return PageResponse.of(found, product -> CatalogPageItem.of(responses.get(product.getId()),
                counts.getOrDefault(product.getId(), 0L), product.getDeletedAt()));
    }
}
