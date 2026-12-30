package com.valeerp.catalog;

import com.valeerp.catalog.model.CatalogMoneySupport;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.audit.AuditSnapshot;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.model.ProductImage;
import com.valeerp.catalog.model.ProductVariant;
import com.valeerp.catalog.model.ProductVariantAttribute;
import com.valeerp.catalog.repository.BrandRepository;
import com.valeerp.catalog.repository.CategoryRepository;
import com.valeerp.catalog.repository.ProductAttributeRepository;
import com.valeerp.catalog.repository.ProductImageRepository;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.catalog.repository.ProductVariantRepository;
import com.valeerp.catalog.repository.UnitOfMeasureRepository;
import com.valeerp.catalog.CatalogProductDtos.AttributeValueDto;
import com.valeerp.catalog.CatalogProductDtos.CreateProductRequest;
import com.valeerp.catalog.CatalogProductDtos.CreateVariantRequest;
import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.CatalogProductDtos.ProductResponse;
import com.valeerp.catalog.CatalogProductDtos.UpdateProductRequest;
import com.valeerp.catalog.CatalogProductDtos.UpdateVariantRequest;
import com.valeerp.catalog.CatalogProductDtos.VariantResponse;
import com.valeerp.catalog.pricing.PriceChangeSource;
import com.valeerp.catalog.pricing.PriceHistoryService;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Catálogo: productos (tipos Odoo) y variantes con SKU. Sin mutar stock físico.
 */
@Service
public class CatalogProductService {

    private final ProductRepository productRepository;
    private final ProductImageRepository imageRepository;
    private final ProductVariantRepository variantRepository;
    private final ProductAttributeRepository attributeRepository;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final UnitOfMeasureRepository unitOfMeasureRepository;
    private final Clock clock;
    private final PriceHistoryService priceHistoryService;
    private final ProductAudit audit;

    public CatalogProductService(ProductRepository productRepository,
                                 ProductImageRepository imageRepository,
                                 ProductVariantRepository variantRepository,
                                 ProductAttributeRepository attributeRepository,
                                 BrandRepository brandRepository,
                                 CategoryRepository categoryRepository,
                                 UnitOfMeasureRepository unitOfMeasureRepository,
                                 Clock clock,
                                 PriceHistoryService priceHistoryService,
                                 ProductAudit audit) {
        this.audit = audit;
        this.priceHistoryService = priceHistoryService;
        this.productRepository = productRepository;
        this.imageRepository = imageRepository;
        this.variantRepository = variantRepository;
        this.attributeRepository = attributeRepository;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.unitOfMeasureRepository = unitOfMeasureRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> listAll() {
        Map<Long, String> mainImages = imageRepository.findByMainTrue().stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getImageUrl, (left, right) -> left));
        return productRepository.findAll().stream()
                .map(product -> toResponse(product, mainImages.get(product.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        Product product = requireProduct(id);
        return toResponse(product, mainImageUrl(product.getId()));
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        return create(request, PriceChangeSource.INITIAL);
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request, PriceChangeSource source) {
        String sku = request.sku().trim().toUpperCase();
        assertSkuFree(sku, null, null);
        assertBarcodeFree(request.barcode(), null, null);
        requireMasters(request.brandId(), request.categoryId(), request.unitOfMeasureId());
        ProductType type = resolveType(request.productType());
        Money listPrice = CatalogMoneySupport.ofAmount(request.listPriceAmount(), request.listPriceCurrency());
        Money standard = request.standardCostAmount() == null
                ? Money.zero(listPrice.currency())
                : CatalogMoneySupport.ofAmount(
                request.standardCostAmount(),
                request.standardCostCurrency() == null ? listPrice.currencyCode() : request.standardCostCurrency());
        Product product = Product.register(
                sku, request.name(), type, request.brandId(), request.categoryId(), request.unitOfMeasureId(),
                request.barcode(), listPrice, request.minStockThreshold(), request.costingMethod(), standard);
        Product saved = productRepository.saveAndFlush(product);
        priceHistoryService.recordChange(saved, null, source);
        audit.created(saved);
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request) {
        return update(id, request, PriceChangeSource.MANUAL);
    }

    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request, PriceChangeSource source) {
        Product product = requireProduct(id);
        AuditSnapshot before = ProductAudit.snapshot(product);
        String sku = request.sku().trim().toUpperCase();
        assertSkuFree(sku, id, null);
        assertBarcodeFree(request.barcode(), id, null);
        requireMasters(request.brandId(), request.categoryId(), request.unitOfMeasureId());
        product.rename(sku, request.name());
        product.changeProductType(resolveType(request.productType()));
        product.changeBarcode(request.barcode());
        product.assignCatalogRefs(request.brandId(), request.categoryId(), request.unitOfMeasureId());
        Money previousPrice = product.getListPrice();
        product.changeListPrice(CatalogMoneySupport.ofAmount(request.listPriceAmount(), request.listPriceCurrency()));
        product.changeMinStockThreshold(request.minStockThreshold());
        if (request.costingMethod() != null) {
            product.changeCostingMethod(request.costingMethod());
        }
        if (request.standardCostAmount() != null) {
            product.changeStandardCost(CatalogMoneySupport.ofAmount(
                    request.standardCostAmount(),
                    request.standardCostCurrency() == null
                            ? product.getListPrice().currencyCode()
                            : request.standardCostCurrency()));
        }
        Product saved = productRepository.saveAndFlush(product);
        priceHistoryService.recordChange(saved, previousPrice, source);
        audit.updated(saved, before);
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse applyIncomingCost(Long id, Money unitCost, int onHandQtyBefore, int incomingQty) {
        Product product = requireProduct(id);
        product.applyIncomingCost(unitCost, onHandQtyBefore, incomingQty);
        return toResponse(productRepository.saveAndFlush(product));
    }

    @Transactional
    public void retire(Long id) {
        Product product = requireProduct(id);
        Instant when = Instant.now(clock);
        String actor = Actors.current();
        for (ProductVariant variant : variantRepository.findByProductIdOrderBySkuAsc(id)) {
            if (!variant.isRetired()) {
                variant.retire(actor, when);
                variantRepository.save(variant);
            }
        }
        AuditSnapshot before = ProductAudit.snapshot(product);
        product.retire(actor, when);
        productRepository.save(product);
        audit.retired(product, before);
    }

    @Transactional(readOnly = true)
    public List<VariantResponse> listVariants(Long productId) {
        requireProduct(productId);
        return variantRepository.findByProductIdOrderBySkuAsc(productId).stream()
                .map(this::toVariantResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VariantResponse getVariant(Long variantId) {
        return toVariantResponse(requireVariantById(variantId));
    }

    @Transactional
    public VariantResponse createVariant(Long productId, CreateVariantRequest request) {
        requireProduct(productId);
        String sku = request.sku().trim().toUpperCase();
        assertSkuFree(sku, null, null);
        assertBarcodeFree(request.barcode(), null, null);
        ProductVariant variant = ProductVariant.open(productId, sku, request.barcode(), request.label());
        applyAttributes(variant, request.attributes());
        return toVariantResponse(variantRepository.save(variant));
    }

    @Transactional
    public VariantResponse updateVariant(Long productId, Long variantId, UpdateVariantRequest request) {
        ProductVariant variant = requireVariant(productId, variantId);
        String sku = request.sku().trim().toUpperCase();
        assertSkuFree(sku, null, variantId);
        assertBarcodeFree(request.barcode(), null, variantId);
        variant.rename(sku, request.label());
        variant.changeBarcode(request.barcode());
        applyAttributes(variant, request.attributes());
        return toVariantResponse(variantRepository.save(variant));
    }

    @Transactional
    public void retireVariant(Long productId, Long variantId) {
        ProductVariant variant = requireVariant(productId, variantId);
        variant.retire(Actors.current(), Instant.now(clock));
        variantRepository.save(variant);
    }

    private void applyAttributes(ProductVariant variant, List<AttributeValueDto> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            throw new DomainException("La variante exige al menos un atributo (p. ej. talla/color)");
        }
        Set<Long> seen = new HashSet<>();
        List<ProductVariantAttribute> mapped = new ArrayList<>();
        for (AttributeValueDto dto : attributes) {
            if (!seen.add(dto.attributeId())) {
                throw new DomainException("Atributo duplicado en la variante: " + dto.attributeId());
            }
            if (!attributeRepository.existsById(dto.attributeId())) {
                throw new DomainException("El atributo " + dto.attributeId() + " no existe");
            }
            mapped.add(ProductVariantAttribute.of(dto.attributeId(), dto.value()));
        }
        variant.replaceAttributes(mapped);
    }

    private void requireMasters(Long brandId, Long categoryId, Long unitOfMeasureId) {
        if (!brandRepository.existsById(brandId)) {
            throw new DomainException("Marca no encontrada: " + brandId);
        }
        if (!categoryRepository.existsById(categoryId)) {
            throw new DomainException("Categoría no encontrada: " + categoryId);
        }
        if (!unitOfMeasureRepository.existsById(unitOfMeasureId)) {
            throw new DomainException("Unidad de medida no encontrada: " + unitOfMeasureId);
        }
    }

    private void assertSkuFree(String sku, Long productId, Long variantId) {
        productRepository.findBySku(sku).ifPresent(existing -> {
            if (productId == null || !existing.getId().equals(productId)) {
                throw new DomainException("El SKU " + sku + " ya está registrado");
            }
        });
        variantRepository.findBySku(sku).ifPresent(existing -> {
            if (variantId == null || !existing.getId().equals(variantId)) {
                throw new DomainException("El SKU " + sku + " ya está registrado");
            }
        });
    }

    private void assertBarcodeFree(String barcode, Long productId, Long variantId) {
        if (barcode == null || barcode.isBlank()) {
            return;
        }
        String normalized = barcode.trim();
        productRepository.findByBarcode(normalized).ifPresent(existing -> {
            if (productId == null || !existing.getId().equals(productId)) {
                throw new DomainException("El código de barras ya está en el producto " + existing.getSku());
            }
        });
        variantRepository.findByBarcode(normalized).ifPresent(existing -> {
            if (variantId == null || !existing.getId().equals(variantId)) {
                throw new DomainException("El código de barras ya está en la variante " + existing.getSku());
            }
        });
    }

    private Product requireProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new DomainException("Producto no encontrado: " + id));
    }

    private ProductVariant requireVariant(Long productId, Long variantId) {
        ProductVariant variant = requireVariantById(variantId);
        if (!variant.getProductId().equals(productId)) {
            throw new DomainException("La variante no pertenece al producto " + productId);
        }
        return variant;
    }

    private ProductVariant requireVariantById(Long variantId) {
        return variantRepository.findById(variantId)
                .orElseThrow(() -> new DomainException("Variante no encontrada: " + variantId));
    }

    /** Convierte un lote de productos con una sola consulta de imágenes. */
    @Transactional(readOnly = true)
    public Map<Long, ProductResponse> toResponses(List<Product> products) {
        if (products.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> mainImages = imageRepository
                .findByProductIdInAndMainTrue(products.stream().map(Product::getId).toList()).stream()
                .collect(Collectors.toMap(ProductImage::getProductId, ProductImage::getImageUrl, (left, right) -> left));
        return products.stream().collect(Collectors.toMap(Product::getId,
                product -> toResponse(product, mainImages.get(product.getId()))));
    }

    public ProductResponse toResponse(Product product) {
        return toResponse(product, mainImageUrl(product.getId()));
    }

    private ProductResponse toResponse(Product product, String imageUrl) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getProductType().name(),
                product.getBarcode(),
                product.getBrandId(),
                product.getCategoryId(),
                product.getUnitOfMeasureId(),
                moneyDto(product.getListPrice()),
                product.getMinStockThreshold(),
                product.getCostingMethod(),
                moneyDto(product.getStandardCost()),
                moneyDto(product.getAverageCost()),
                moneyDto(product.valuationCost()),
                imageUrl
        ,
                product.getCreatedAt(), product.getCreatedBy(), product.getUpdatedAt(), product.getUpdatedBy());
    }

    private ProductType resolveType(String raw) {
        if (raw == null || raw.isBlank()) {
            return ProductType.STORABLE;
        }
        return ProductType.parse(raw);
    }

    private String mainImageUrl(Long productId) {
        return imageRepository.findByProductIdAndMainTrue(productId)
                .map(ProductImage::getImageUrl)
                .orElse(null);
    }

    private VariantResponse toVariantResponse(ProductVariant variant) {
        List<AttributeValueDto> attributes = variant.getAttributes().stream()
                .map(item -> new AttributeValueDto(item.getAttributeId(), item.getValue()))
                .toList();
        return new VariantResponse(
                variant.getId(),
                variant.getProductId(),
                variant.getSku(),
                variant.getBarcode(),
                variant.getLabel(),
                attributes
        ,
                variant.getCreatedAt(), variant.getCreatedBy(), variant.getUpdatedAt(), variant.getUpdatedBy());
    }

    private static MoneyDto moneyDto(Money money) {
        if (money == null) {
            return null;
        }
        return new MoneyDto(money.amount(), money.currencyCode());
    }
}
