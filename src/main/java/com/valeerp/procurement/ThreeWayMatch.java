package com.valeerp.procurement;

import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.PurchaseOrderDetail;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Contrasta orden de compra, recepción y factura de proveedor por producto. */
public final class ThreeWayMatch {

    public enum Status { MATCHED, MISMATCHED, NOT_LINKED }

    public enum Issue {
        NOT_IN_ORDER,
        NO_PRODUCT,
        BILLED_OVER_RECEIVED,
        BILLED_OVER_ORDERED,
        PRICE_DIFFERENCE,
        CURRENCY_MISMATCH
    }

    public record Tolerance(int quantity, BigDecimal pricePercent) {
        boolean quantityDiffers(int difference) {
            return Math.abs(difference) > quantity;
        }

        boolean priceDiffers(Money ordered, Money billed) {
            if (ordered.equals(billed)) {
                return false;
            }
            BigDecimal variation = ProcurementScopes.variation(ordered.amount(), billed.amount());
            return variation == null || variation.abs().compareTo(pricePercent) > 0;
        }
    }

    public record Line(Long productId, String description, int orderedQuantity, int receivedQuantity,
                       int billedQuantity, int previouslyBilledQuantity, int quantityDifference,
                       Money orderedPrice, Money billedPrice, Money priceDifference,
                       BigDecimal priceDifferencePercent, Set<Issue> issues) {
    }

    public record Result(Long billId, Long purchaseOrderId, Status status, int issueCount,
                         Money billedAmount, Money expectedAmount, Money amountDifference, List<Line> lines) {
    }

    private ThreeWayMatch() {
    }

    public static Result notLinked(VendorBill bill) {
        return new Result(bill.getId(), null, Status.NOT_LINKED, 0, bill.getUntaxedAmount(), null, null, List.of());
    }

    public static Result evaluate(VendorBill bill, PurchaseOrder order, List<VendorBill> otherBills, Tolerance tolerance) {
        Map<Long, Ordered> ordered = new LinkedHashMap<>();
        for (PurchaseOrderDetail detail : order.activeDetails()) {
            Long productId = detail.getProduct().getId();
            int received = detail.getReceivedQuantity() == null ? 0 : detail.getReceivedQuantity();
            ordered.merge(productId,
                    new Ordered(detail.getProduct().getName(), detail.getQuantity(), received, detail.getUnitCost()),
                    Ordered::plus);
        }
        Map<Long, Integer> previous = new LinkedHashMap<>();
        for (VendorBill other : otherBills) {
            if (other.getId().equals(bill.getId()) || other.getStatus() == VendorBillStatus.ANULADA
                    || other.getId() > bill.getId()) {
                continue;
            }
            for (VendorBillLine line : other.getLines()) {
                if (line.getProductId() != null) {
                    previous.merge(line.getProductId(), line.getQuantity(), Integer::sum);
                }
            }
        }

        List<Line> lines = new ArrayList<>();
        Map<Long, List<VendorBillLine>> billed = new LinkedHashMap<>();
        for (VendorBillLine line : bill.getLines()) {
            if (line.getProductId() == null) {
                lines.add(unmatched(line, Issue.NO_PRODUCT));
            } else if (!ordered.containsKey(line.getProductId())) {
                lines.add(unmatched(line, Issue.NOT_IN_ORDER));
            } else {
                billed.computeIfAbsent(line.getProductId(), key -> new ArrayList<>()).add(line);
            }
        }

        Money expected = Money.zero(order.getTotalAmount().currency());
        for (Map.Entry<Long, Ordered> entry : ordered.entrySet()) {
            Long productId = entry.getKey();
            Ordered po = entry.getValue();
            int before = previous.getOrDefault(productId, 0);
            List<VendorBillLine> billLines = billed.getOrDefault(productId, List.of());
            if (billLines.isEmpty()) {
                // Una factura parcial puede omitir productos de la orden.
                lines.add(new Line(productId, po.name(), po.quantity(), po.received(), 0, before,
                        before - po.received(), po.price(), null, null, null, EnumSet.noneOf(Issue.class)));
                continue;
            }
            int billedTotal = billLines.stream().mapToInt(VendorBillLine::getQuantity).sum();
            expected = expected.plus(po.price().times(billedTotal));
            for (VendorBillLine line : billLines) {
                lines.add(compare(productId, po, line, billedTotal, before, tolerance));
            }
        }

        int issueCount = lines.stream().mapToInt(line -> line.issues().size()).sum();
        Money billedAmount = bill.getUntaxedAmount();
        Money difference = billedAmount.currencyCode().equals(expected.currencyCode()) ? billedAmount.minus(expected) : null;
        return new Result(bill.getId(), order.getId(), issueCount == 0 ? Status.MATCHED : Status.MISMATCHED,
                issueCount, billedAmount, expected, difference, lines);
    }

    private static Line compare(Long productId, Ordered po, VendorBillLine line, int billedTotal, int before,
                                Tolerance tolerance) {
        Set<Issue> issues = EnumSet.noneOf(Issue.class);
        int cumulative = before + billedTotal;
        if (cumulative > po.received() && tolerance.quantityDiffers(cumulative - po.received())) {
            issues.add(Issue.BILLED_OVER_RECEIVED);
        }
        if (cumulative > po.quantity() && tolerance.quantityDiffers(cumulative - po.quantity())) {
            issues.add(Issue.BILLED_OVER_ORDERED);
        }
        Money billedPrice = line.getUnitPrice();
        Money priceDifference = null;
        BigDecimal percent = null;
        if (!billedPrice.currencyCode().equals(po.price().currencyCode())) {
            issues.add(Issue.CURRENCY_MISMATCH);
        } else {
            priceDifference = billedPrice.minus(po.price());
            percent = ProcurementScopes.variation(po.price().amount(), billedPrice.amount());
            if (tolerance.priceDiffers(po.price(), billedPrice)) {
                issues.add(Issue.PRICE_DIFFERENCE);
            }
        }
        return new Line(productId, po.name(), po.quantity(), po.received(), line.getQuantity(), before,
                cumulative - po.received(), po.price(), billedPrice, priceDifference, percent, issues);
    }

    private static Line unmatched(VendorBillLine line, Issue issue) {
        return new Line(line.getProductId(), line.getDescription(), 0, 0, line.getQuantity(), 0,
                line.getQuantity(), null, line.getUnitPrice(), null, null, EnumSet.of(issue));
    }

    private record Ordered(String name, int quantity, int received, Money price) {
        Ordered plus(Ordered other) {
            return new Ordered(name, quantity + other.quantity, received + other.received, price);
        }
    }
}
