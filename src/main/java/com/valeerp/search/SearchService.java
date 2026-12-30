package com.valeerp.search;

import com.valeerp.catalog.model.Product;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.ErpLinks;
import com.valeerp.kernel.security.PermissionGuard;
import com.valeerp.procurement.VendorBill;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Búsqueda global acotada a la compañía activa y a los permisos del actor. */
@Service
public class SearchService {

    private static final String SEPARATOR = " · ";
    private static final Set<String> SUPPLIER_PROFILE_ROLES = Set.of("ROLE_ADMIN", "ROLE_COMPRAS");

    private final SearchQueries queries;
    private final PermissionGuard permissions;
    private final int defaultLimit;
    private final int maxLimit;
    private final int minLength;

    public SearchService(SearchQueries queries, PermissionGuard permissions,
                         @Value("${valeerp.search.default-limit}") int defaultLimit,
                         @Value("${valeerp.search.max-limit}") int maxLimit,
                         @Value("${valeerp.search.min-length}") int minLength) {
        this.queries = queries;
        this.permissions = permissions;
        this.defaultLimit = defaultLimit;
        this.maxLimit = maxLimit;
        this.minLength = minLength;
    }

    @Transactional(readOnly = true)
    public List<SearchResult> search(String q, Integer limit) {
        int size = limit == null ? defaultLimit : limit;
        if (size < 1) {
            throw new DomainException("El límite de resultados debe ser positivo");
        }
        size = Math.min(size, maxLimit);
        String term = q == null ? "" : q.trim();
        if (term.length() < minLength) {
            return List.of();
        }
        Set<String> granted = permissions.current();
        List<List<SearchResult>> groups = new ArrayList<>();
        for (SearchType type : SearchType.values()) {
            if (granted.contains(type.permission().code())) {
                groups.add(find(type, term, size));
            }
        }
        List<SearchResult> results = new ArrayList<>();
        for (int index = 0; index < size && results.size() < size; index++) {
            for (List<SearchResult> group : groups) {
                if (index < group.size() && results.size() < size) {
                    results.add(group.get(index));
                }
            }
        }
        return results;
    }

    private List<SearchResult> find(SearchType type, String term, int size) {
        return switch (type) {
            case PRODUCT -> queries.products(term, size).stream().map(SearchService::of).toList();
            case SUPPLIER -> {
                boolean profile = opensSupplierProfile();
                yield queries.suppliers(term, size).stream().map(supplier -> of(supplier, profile)).toList();
            }
            case PURCHASE_ORDER -> queries.purchaseOrders(term, size).stream().map(SearchService::of).toList();
            case VENDOR_BILL -> queries.vendorBills(term, size).stream().map(this::of).toList();
        };
    }

    private static SearchResult of(Product product) {
        return new SearchResult(SearchType.PRODUCT, product.getId(), product.getName(),
                join(product.getSku(), product.getBarcode()), ErpLinks.product(product.getId()));
    }

    private static SearchResult of(Supplier supplier, boolean profile) {
        return new SearchResult(SearchType.SUPPLIER, supplier.getId(), supplier.getName(),
                join(supplier.getTaxId(), supplier.getEmail()),
                profile ? ErpLinks.supplierProfile(supplier.getId()) : ErpLinks.SUPPLIERS);
    }

    private static SearchResult of(PurchaseOrder order) {
        return new SearchResult(SearchType.PURCHASE_ORDER, order.getId(), "Orden de compra #" + order.getId(),
                join(order.getSupplier().getName(), order.getReference(),
                        order.getStatus() == null ? null : order.getStatus().name()),
                ErpLinks.purchaseOrder(order.getId()));
    }

    private SearchResult of(VendorBill bill) {
        return new SearchResult(SearchType.VENDOR_BILL, bill.getId(), bill.getDocumentNumber(),
                join(queries.supplierName(bill.getSupplierId()), bill.getStatus().name()), ErpLinks.VENDOR_BILLS);
    }

    private static boolean opensSupplierProfile() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(SUPPLIER_PROFILE_ROLES::contains);
    }

    private static String join(String... parts) {
        return Stream.of(parts).filter(part -> part != null && !part.isBlank()).collect(Collectors.joining(SEPARATOR));
    }
}
