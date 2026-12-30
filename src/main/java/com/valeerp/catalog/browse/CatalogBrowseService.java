package com.valeerp.catalog.browse;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Attribute;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Detail;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Filter;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Label;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Option;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Summary;
import com.valeerp.catalog.browse.CatalogBrowseDtos.Variant;
import com.valeerp.catalog.browse.CatalogBrowseDtos.VariantFilter;
import com.valeerp.catalog.model.Brand;
import com.valeerp.catalog.model.Category;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductAttribute;
import com.valeerp.catalog.model.ProductImage;
import com.valeerp.catalog.model.ProductVariant;
import com.valeerp.catalog.model.UnitOfMeasure;
import com.valeerp.catalog.repository.ProductAttributeRepository;
import com.valeerp.catalog.repository.ProductImageRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Vistas de lectura del catálogo para el ERP, con nombres de maestros y variantes. */
@Service
@Transactional(readOnly = true)
public class CatalogBrowseService {

    private static final String UNKNOWN_ATTRIBUTE = "Atributo";
    private static final String PRODUCT_LABEL_PREFIX = "product-";
    private static final String VARIANT_LABEL_PREFIX = "variant-";

    private final CatalogBrowseRepository repository;
    private final ProductImageRepository imageRepository;
    private final ProductAttributeRepository attributeRepository;

    public CatalogBrowseService(CatalogBrowseRepository repository,
                                ProductImageRepository imageRepository,
                                ProductAttributeRepository attributeRepository) {
        this.repository = repository;
        this.imageRepository = imageRepository;
        this.attributeRepository = attributeRepository;
    }

    public List<Summary> list(Filter filter) {
        Masters masters = masters();
        Map<Long, List<ProductVariant>> variants = repository.variants().stream()
                .collect(Collectors.groupingBy(ProductVariant::getProductId));
        Map<Long, String> images = new HashMap<>();
        for (ProductImage image : imageRepository.findByMainTrue()) {
            images.putIfAbsent(image.getProductId(), image.getImageUrl());
        }
        String term = filter.search() == null ? "" : filter.search().trim().toLowerCase(Locale.ROOT);
        List<Summary> result = new ArrayList<>();
        for (Product product : repository.products()) {
            List<ProductVariant> own = variants.getOrDefault(product.getId(), List.of());
            Summary summary = summary(product, own, masters, images.get(product.getId()));
            if (matches(summary, own, filter, term)) {
                result.add(summary);
            }
        }
        return result;
    }

    public Detail get(Long id) {
        Product product = repository.product(id)
                .orElseThrow(() -> new DomainException("Producto no encontrado: " + id));
        List<ProductVariant> own = repository.variantsOf(id);
        String image = imageRepository.findByProductIdAndMainTrue(id).map(ProductImage::getImageUrl).orElse(null);
        Summary summary = summary(product, own, masters(), image);
        Map<Long, String> attributeNames = attributeRepository.findAll().stream()
                .collect(Collectors.toMap(ProductAttribute::getId, ProductAttribute::getName));
        List<Variant> variants = own.stream()
                .map(variant -> new Variant(
                        variant.getId(),
                        variant.getProductId(),
                        variant.getSku(),
                        variant.getBarcode(),
                        summary.listPrice(),
                        variant.getAttributes().stream()
                                .map(item -> new Attribute(
                                        attributeNames.getOrDefault(item.getAttributeId(), UNKNOWN_ATTRIBUTE),
                                        item.getValue()))
                                .toList(),
                        variant.getDeletedAt()))
                .toList();
        return Detail.of(summary, product.getBarcode(), product.getCostingMethod(), variants);
    }

    public List<Option> brands() {
        return repository.brands().stream()
                .filter(brand -> !brand.isRetired())
                .map(brand -> new Option(brand.getId(), brand.getName()))
                .toList();
    }

    public List<Option> categories() {
        return repository.categories().stream()
                .filter(category -> !category.isRetired())
                .map(category -> new Option(category.getId(), category.getName()))
                .toList();
    }

    /** Etiquetas imprimibles: cada producto vigente y sus variantes vigentes. */
    public List<Label> labels() {
        Map<Long, List<ProductVariant>> variants = repository.variants().stream()
                .filter(variant -> !variant.isRetired())
                .collect(Collectors.groupingBy(ProductVariant::getProductId));
        List<Label> labels = new ArrayList<>();
        for (Product product : repository.products()) {
            if (product.isRetired()) {
                continue;
            }
            MoneyDto price = money(product.getListPrice());
            labels.add(new Label(PRODUCT_LABEL_PREFIX + product.getId(), product.getId(), product.getSku(),
                    product.getName(), null, codeOf(product.getBarcode(), product.getSku()), price));
            for (ProductVariant variant : variants.getOrDefault(product.getId(), List.of())) {
                labels.add(new Label(VARIANT_LABEL_PREFIX + variant.getId(), product.getId(), variant.getSku(),
                        product.getName(), variantLabel(variant), codeOf(variant.getBarcode(), variant.getSku()),
                        price));
            }
        }
        return labels;
    }

    private static String codeOf(String barcode, String sku) {
        return barcode == null || barcode.isBlank() ? sku : barcode;
    }

    private static String variantLabel(ProductVariant variant) {
        if (variant.getLabel() != null && !variant.getLabel().isBlank()) {
            return variant.getLabel();
        }
        return variant.getAttributes().stream().map(item -> item.getValue()).collect(Collectors.joining(" / "));
    }

    private static boolean matches(Summary product, List<ProductVariant> variants, Filter filter, String term) {
        if (!filter.includeRetired() && product.deletedAt() != null) {
            return false;
        }
        if (!term.isEmpty() && !contains(product.name(), term) && !contains(product.sku(), term)
                && variants.stream().noneMatch(variant -> contains(variant.getSku(), term))) {
            return false;
        }
        if (filter.productType() != null && product.productType() != filter.productType()) {
            return false;
        }
        if (filter.brandId() != null && !filter.brandId().equals(product.brandId())) {
            return false;
        }
        if (filter.categoryId() != null && !filter.categoryId().equals(product.categoryId())) {
            return false;
        }
        if (filter.variants() == VariantFilter.WITH && product.variantCount() == 0) {
            return false;
        }
        return filter.variants() != VariantFilter.WITHOUT || product.variantCount() == 0;
    }

    private static boolean contains(String value, String term) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(term);
    }

    private Masters masters() {
        return new Masters(
                repository.brands().stream().collect(Collectors.toMap(Brand::getId, Brand::getName)),
                repository.categories().stream().collect(Collectors.toMap(Category::getId, Category::getName)),
                repository.units().stream().collect(Collectors.toMap(UnitOfMeasure::getId, UnitOfMeasure::getName)));
    }

    private static Summary summary(Product product, List<ProductVariant> variants, Masters masters, String image) {
        int active = (int) variants.stream().filter(variant -> !variant.isRetired()).count();
        return new Summary(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getProductType() == null ? ProductType.STORABLE : product.getProductType(),
                product.getBrandId(),
                masters.brands().getOrDefault(product.getBrandId(), ""),
                product.getCategoryId(),
                masters.categories().getOrDefault(product.getCategoryId(), ""),
                product.getUnitOfMeasureId(),
                masters.units().getOrDefault(product.getUnitOfMeasureId(), ""),
                money(product.getListPrice()),
                image,
                active,
                product.getDeletedAt());
    }

    private static MoneyDto money(Money money) {
        return new MoneyDto(money.amount(), money.currencyCode());
    }

    private record Masters(Map<Long, String> brands, Map<Long, String> categories, Map<Long, String> units) {
    }
}
