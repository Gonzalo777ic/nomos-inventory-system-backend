package com.valeerp.search;

import com.valeerp.catalog.model.Product;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.VendorBill;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;

/** Consultas de búsqueda; el filtro de compañía de Hibernate acota cada resultado. */
@Repository
public class SearchQueries {

    private static final long NO_ID = -1L;

    private final EntityManager entityManager;

    public SearchQueries(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<Product> products(String term, int limit) {
        return run("""
                SELECT p FROM Product p
                WHERE p.deletedAt IS NULL AND (LOWER(p.name) LIKE :term ESCAPE '!' OR LOWER(p.sku) LIKE :term ESCAPE '!'
                   OR LOWER(p.barcode) LIKE :term ESCAPE '!')
                ORDER BY p.name, p.id
                """, Product.class, term, limit).getResultList();
    }

    public List<Supplier> suppliers(String term, int limit) {
        return run("""
                SELECT s FROM Supplier s
                WHERE s.deletedAt IS NULL AND (LOWER(s.name) LIKE :term ESCAPE '!' OR LOWER(s.taxId) LIKE :term ESCAPE '!'
                   OR LOWER(s.email) LIKE :term ESCAPE '!' OR LOWER(s.contactName) LIKE :term ESCAPE '!')
                ORDER BY s.name, s.id
                """, Supplier.class, term, limit).getResultList();
    }

    public List<PurchaseOrder> purchaseOrders(String term, int limit) {
        return run("""
                SELECT o FROM PurchaseOrder o JOIN FETCH o.supplier s
                WHERE o.id = :id OR LOWER(o.reference) LIKE :term ESCAPE '!'
                   OR LOWER(s.name) LIKE :term ESCAPE '!'
                ORDER BY o.orderDate DESC, o.id DESC
                """, PurchaseOrder.class, term, limit)
                .setParameter("id", idOf(term))
                .getResultList();
    }

    public List<VendorBill> vendorBills(String term, int limit) {
        return run("""
                SELECT b FROM VendorBill b
                WHERE b.id = :id OR LOWER(b.documentNumber) LIKE :term ESCAPE '!'
                   OR b.supplierId IN (SELECT s.id FROM Supplier s WHERE LOWER(s.name) LIKE :term ESCAPE '!')
                ORDER BY b.billDate DESC, b.id DESC
                """, VendorBill.class, term, limit)
                .setParameter("id", idOf(term))
                .getResultList();
    }

    public String supplierName(Long supplierId) {
        Supplier supplier = entityManager.find(Supplier.class, supplierId);
        return supplier == null ? null : supplier.getName();
    }

    private <T> TypedQuery<T> run(String jpql, Class<T> type, String term, int limit) {
        String escaped = term.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return entityManager.createQuery(jpql, type)
                .setParameter("term", "%" + escaped + "%")
                .setMaxResults(limit);
    }

    private static long idOf(String term) {
        String digits = term.startsWith("#") ? term.substring(1) : term;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ex) {
            return NO_ID;
        }
    }
}
