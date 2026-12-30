package com.valeerp.procurement;

import com.valeerp.procurement.model.SupplierDocumentKind;
import com.valeerp.procurement.model.SupplierStanding;
import com.valeerp.kernel.Currency;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/** Política de documento y valores iniciales para dar de alta un proveedor. */
@Service
public class SupplierOnboarding {

    private final ProcurementProperties properties;
    private final PurchaseCatalogService catalog;

    public SupplierOnboarding(ProcurementProperties properties, PurchaseCatalogService catalog) {
        this.properties = properties;
        this.catalog = catalog;
    }

    public View view() {
        Long voucherTypeId = catalog.voucherTypes().stream()
                .filter(type -> type.getCode().equals(properties.getDefaultVoucherCode()))
                .map(PurchaseVoucherType::getId)
                .findFirst()
                .orElse(null);
        Long paymentTermId = catalog.paymentTerms().stream()
                .filter(term -> term.getCode().equals(properties.getDefaultPaymentTermCode()))
                .map(PurchasePaymentTerm::getId)
                .findFirst()
                .orElse(null);
        return new View(
                SupplierDocumentPolicy.RUC_LENGTH,
                SupplierDocumentPolicy.DNI_LENGTH,
                SupplierDocumentPolicy.RUC_MODULUS,
                SupplierDocumentPolicy.RUC_WEIGHTS,
                SupplierDocumentPolicy.rucPrefixes(),
                SupplierDocumentKind.DNI.name(),
                SupplierDocumentPolicy.COUNTRY,
                SupplierStanding.APPROVED.name(),
                Currency.PEN.code(),
                voucherTypeId,
                paymentTermId,
                properties.getDefaultTaxKind()
        );
    }

    public record View(
            int rucLength,
            int dniLength,
            int rucModulus,
            List<Integer> rucWeights,
            Map<String, String> rucPrefixes,
            String dniKind,
            String countryCode,
            String standing,
            String currencyCode,
            Long voucherTypeId,
            Long paymentTermId,
            String taxKind
    ) {
    }
}
