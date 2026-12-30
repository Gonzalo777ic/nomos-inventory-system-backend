package com.valeerp.catalog.pricing;

import com.valeerp.catalog.ProductAudit;
import com.valeerp.audit.AuditSnapshot;
import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.browse.CatalogBrowseRepository;
import com.valeerp.catalog.pricing.PriceHistoryDtos.Entry;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PriceHistoryService {

    private static final int RECENT_LIMIT = 200;

    private final PriceHistoryRepository historyRepository;
    private final ProductRepository productRepository;
    private final CatalogBrowseRepository browseRepository;
    private final Clock clock;
    private final ProductAudit audit;

    public PriceHistoryService(PriceHistoryRepository historyRepository,
                               ProductRepository productRepository,
                               CatalogBrowseRepository browseRepository,
                               Clock clock,
                               ProductAudit audit) {
        this.audit = audit;
        this.historyRepository = historyRepository;
        this.productRepository = productRepository;
        this.browseRepository = browseRepository;
        this.clock = clock;
    }

    /** Anexa el cambio solo si el precio difiere del anterior. */
    @Transactional
    public void recordChange(Product product, Money previous, PriceChangeSource source) {
        Money next = product.getListPrice();
        if (next.equals(previous)) {
            return;
        }
        historyRepository.save(PriceHistoryEntry.record(
                product.getId(), previous, next, source, PriceActor.current(), Instant.now(clock)));
    }

    @Transactional
    public void changeListPrice(Long productId, BigDecimal amount) {
        Product product = productRepository.findById(productId)
                .filter(found -> !found.isRetired())
                .orElseThrow(() -> new DomainException("Producto no encontrado: " + productId));
        AuditSnapshot before = ProductAudit.snapshot(product);
        Money previous = product.getListPrice();
        product.changeListPrice(Money.of(amount, previous.currency()));
        productRepository.save(product);
        recordChange(product, previous, PriceChangeSource.MANUAL);
        audit.updated(product, before);
    }

    @Transactional(readOnly = true)
    public List<Entry> ofProduct(Long productId) {
        Product product = browseRepository.product(productId)
                .orElseThrow(() -> new DomainException("Producto no encontrado: " + productId));
        return historyRepository.findByProductIdOrderByChangedAtDescIdDesc(productId).stream()
                .filter(entry -> !entry.isRetired())
                .map(entry -> toEntry(entry, product))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Entry> recent() {
        List<PriceHistoryEntry> entries = historyRepository.findAllByOrderByChangedAtDescIdDesc(
                PageRequest.of(0, RECENT_LIMIT));
        if (entries.isEmpty()) {
            return List.of();
        }
        Map<Long, Product> products = browseRepository.products().stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        return entries.stream().filter(entry -> !entry.isRetired())
                .map(entry -> toEntry(entry, products.get(entry.getProductId()))).toList();
    }

    private static Entry toEntry(PriceHistoryEntry entry, Product product) {
        return new Entry(
                entry.getId(),
                entry.getProductId(),
                product == null ? null : product.getSku(),
                product == null ? null : product.getName(),
                money(entry.getPreviousPrice()),
                money(entry.getNewPrice()),
                entry.getSource(),
                entry.getChangedBy(),
                entry.getChangedByName(),
                entry.getChangedAt());
    }

    private static MoneyDto money(Money money) {
        return money == null ? null : new MoneyDto(money.amount(), money.currencyCode());
    }
}
