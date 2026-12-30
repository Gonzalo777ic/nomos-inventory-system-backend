package com.valeerp.procurement;

import com.valeerp.procurement.model.SupplierDocumentKind;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Formato convencional del RUC y del DNI peruanos. */
public final class SupplierDocumentPolicy {

    public static final int RUC_LENGTH = 11;
    public static final int DNI_LENGTH = 8;
    public static final String COUNTRY = "PE";
    public static final int RUC_MODULUS = 11;
    public static final List<Integer> RUC_WEIGHTS = List.of(5, 4, 3, 2, 7, 6, 5, 4, 3, 2);

    private static final int PREFIX_LENGTH = 2;
    private static final Map<String, SupplierDocumentKind> RUC_PREFIXES = prefixes();

    private SupplierDocumentPolicy() {
    }

    private static Map<String, SupplierDocumentKind> prefixes() {
        Map<String, SupplierDocumentKind> map = new LinkedHashMap<>();
        map.put("10", SupplierDocumentKind.RUC_10);
        map.put("15", SupplierDocumentKind.RUC_10);
        map.put("16", SupplierDocumentKind.RUC_10);
        map.put("17", SupplierDocumentKind.RUC_10);
        map.put("20", SupplierDocumentKind.RUC_20);
        return map;
    }

    public static Map<String, String> rucPrefixes() {
        Map<String, String> map = new LinkedHashMap<>();
        RUC_PREFIXES.forEach((prefix, kind) -> map.put(prefix, kind.name()));
        return map;
    }

    public static boolean isConventionalRuc(String value) {
        if (value == null || value.length() != RUC_LENGTH || !value.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return false;
        }
        if (!RUC_PREFIXES.containsKey(value.substring(0, PREFIX_LENGTH))) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < RUC_WEIGHTS.size(); i++) {
            sum += (value.charAt(i) - '0') * RUC_WEIGHTS.get(i);
        }
        int expected = (RUC_MODULUS - sum % RUC_MODULUS) % 10;
        return expected == value.charAt(RUC_LENGTH - 1) - '0';
    }

    public static Optional<SupplierDocumentKind> rucKind(String value) {
        if (value == null || value.length() < PREFIX_LENGTH) {
            return Optional.empty();
        }
        return Optional.ofNullable(RUC_PREFIXES.get(value.substring(0, PREFIX_LENGTH)));
    }
}
