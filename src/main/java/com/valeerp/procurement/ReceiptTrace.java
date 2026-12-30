package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.PurchaseOrderDtos.ReceiptLineRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Lote, vencimiento y series declarados al recibir una línea de compra. */
public record ReceiptTrace(String lotNumber, LocalDate expirationDate, List<String> serialNumbers) {

    public static final int LOT_MAX = 80;
    public static final int SERIAL_MAX = 120;
    public static final ReceiptTrace NONE = new ReceiptTrace(null, null, List.of());

    public static Map<Long, ReceiptTrace> byDetail(List<ReceiptLineRequest> lines) {
        Map<Long, ReceiptTrace> traces = new HashMap<>();
        if (lines == null) {
            return traces;
        }
        for (ReceiptLineRequest line : lines) {
            ReceiptTrace trace = of(line);
            ReceiptTrace previous = traces.putIfAbsent(line.detailId(), trace);
            if (previous != null && (!previous.equals(NONE) || !trace.equals(NONE))) {
                throw new DomainException("Declara una sola vez la línea " + line.detailId() + " cuando lleva lote o series");
            }
        }
        return traces;
    }

    static ReceiptTrace of(ReceiptLineRequest line) {
        String lot = normalize(line.lotNumber(), LOT_MAX, "El número de lote");
        Set<String> serials = new LinkedHashSet<>();
        if (line.serialNumbers() != null) {
            for (String raw : line.serialNumbers()) {
                String serial = normalize(raw, SERIAL_MAX, "El número de serie");
                if (serial != null && !serials.add(serial)) {
                    throw new DomainException("El número de serie " + serial + " está repetido");
                }
            }
        }
        if (!serials.isEmpty() && serials.size() != line.quantity()) {
            throw new DomainException("Registra un número de serie por cada unidad recibida (" + line.quantity() + ")");
        }
        if (lot == null && line.expirationDate() == null && serials.isEmpty()) {
            return NONE;
        }
        return new ReceiptTrace(lot, line.expirationDate(), List.copyOf(new ArrayList<>(serials)));
    }

    private static String normalize(String raw, int max, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if (value.length() > max) {
            throw new DomainException(label + " admite hasta " + max + " caracteres");
        }
        return value;
    }
}
