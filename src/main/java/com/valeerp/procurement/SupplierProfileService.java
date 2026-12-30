package com.valeerp.procurement;

import com.valeerp.integration.PurchaseLedgerPort;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.model.Supplier;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.procurement.repository.SupplierRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.procurement.SupplierProfileDtos.Balance;
import com.valeerp.procurement.SupplierProfileDtos.DocumentEntry;
import com.valeerp.procurement.SupplierProfileDtos.DocumentType;
import com.valeerp.procurement.SupplierProfileDtos.FileKindView;
import com.valeerp.procurement.SupplierProfileDtos.FileRequest;
import com.valeerp.procurement.SupplierProfileDtos.FileView;
import com.valeerp.procurement.SupplierProfileDtos.HistoryEntry;
import com.valeerp.procurement.SupplierProfileDtos.Profile;
import com.valeerp.procurement.SupplierProfileDtos.SupplierView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SupplierProfileService {


    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository orders;
    private final VendorBillRepository bills;
    private final VendorReturnRepository returns;
    private final FrameworkAgreementRepository agreements;
    private final SupplierFileRepository files;
    private final PurchaseLedgerPort ledger;
    private final Clock clock;

    public SupplierProfileService(SupplierRepository suppliers, PurchaseOrderRepository orders, VendorBillRepository bills,
                                  VendorReturnRepository returns, FrameworkAgreementRepository agreements,
                                  SupplierFileRepository files, PurchaseLedgerPort ledger, Clock clock) {
        this.suppliers = suppliers;
        this.orders = orders;
        this.bills = bills;
        this.returns = returns;
        this.agreements = agreements;
        this.files = files;
        this.ledger = ledger;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Profile profile(Long supplierId) {
        Supplier supplier = requireSupplier(supplierId);
        LocalDate today = today();
        List<PurchaseOrder> history = orders.findBySupplierId(supplierId).stream()
                .sorted(Comparator.comparing(PurchaseOrder::getOrderDate).thenComparing(PurchaseOrder::getId).reversed())
                .toList();
        List<VendorBill> supplierBills = bills.findBySupplierIdOrderByBillDateDescIdDesc(supplierId);
        List<VendorReturn> supplierReturns = returns.findBySupplierIdWithLines(supplierId);

        List<DocumentEntry> documents = new ArrayList<>();
        supplierBills.forEach(bill -> documents.add(new DocumentEntry(DocumentType.BILL, bill.getId(),
                bill.getDocumentNumber(), bill.getBillDate(), bill.getStatus().name(), bill.getTotalAmount())));
        supplierReturns.forEach(ret -> documents.add(new DocumentEntry(DocumentType.RETURN, ret.getId(),
                ret.getReason(), ret.getReturnDate(), ret.getStatus().name(), returnTotal(ret))));
        agreements.findBySupplierIdOrderByValidFromDesc(supplierId).forEach(agreement -> documents.add(
                new DocumentEntry(DocumentType.AGREEMENT, agreement.getId(), agreement.getCode(),
                        agreement.getValidFrom(), agreement.getStatus().name(), null)));
        documents.sort(Comparator.comparing(DocumentEntry::date, Comparator.nullsLast(Comparator.reverseOrder())));

        return new Profile(
                new SupplierView(supplier.getId(), supplier.getName(), supplier.getTaxId(), supplier.getEmail(),
                        supplier.getPhone(), supplier.getAddress(), supplier.getContactName(),
                        supplier.getStanding() == null ? null : supplier.getStanding().name(), supplier.getCurrencyCode()),
                balance(history, supplierBills),
                SupplierKpis.compute(history, supplierReturns, legacyReceiptDates(history), today),
                history.stream().map(order -> new HistoryEntry(order.getId(), order.getOrderDate(), order.getDeliveryDate(),
                        order.getStatus().name(), order.getTotalAmount(), order.activeDetails().size())).toList(),
                documents,
                files.findBySupplierIdOrderByIdDesc(supplierId).stream().map(file -> FileView.of(file, today)).toList(),
                Arrays.stream(SupplierFileKind.values()).map(kind -> new FileKindView(kind, kind.label())).toList(),
                history.stream().anyMatch(order -> ProcurementScopes.isCommitted(order.getStatus())));
    }

    @Transactional
    public FileView addFile(Long supplierId, FileRequest request) {
        requireSupplier(supplierId);
        SupplierFile file = SupplierFile.register(supplierId, request.kind(), request.title(), request.reference(),
                request.issuedOn(), request.expiresOn(), request.url());
        return FileView.of(files.save(file), today());
    }

    @Transactional
    public void retireFile(Long supplierId, Long fileId) {
        SupplierFile file = files.findById(fileId)
                .filter(found -> found.getSupplierId().equals(supplierId))
                .orElseThrow(() -> new DomainException("Documento no encontrado"));
        file.retire(Actors.current(), Instant.now(clock));
        files.save(file);
    }

    private Balance balance(List<PurchaseOrder> history, List<VendorBill> supplierBills) {
        MoneyTotals outstanding = new MoneyTotals();
        MoneyTotals drafts = new MoneyTotals();
        MoneyTotals paid = new MoneyTotals();
        MoneyTotals purchased = new MoneyTotals();
        int outstandingCount = 0;
        for (VendorBill bill : supplierBills) {
            switch (bill.getStatus()) {
                case CONTABILIZADA -> {
                    outstanding.add(bill.getTotalAmount());
                    outstandingCount++;
                }
                case BORRADOR -> drafts.add(bill.getTotalAmount());
                case PAGADA -> paid.add(bill.getTotalAmount());
                case ANULADA -> { }
            }
        }
        history.stream().filter(order -> ProcurementScopes.isCommitted(order.getStatus()))
                .forEach(order -> purchased.add(order.getTotalAmount()));
        return new Balance(outstanding.values(), drafts.values(), paid.values(), purchased.values(), outstandingCount);
    }

    private Map<Long, LocalDate> legacyReceiptDates(List<PurchaseOrder> history) {
        Map<Long, LocalDate> dates = new HashMap<>();
        for (PurchaseOrder order : history) {
            boolean missing = order.activeDetails().stream().anyMatch(line -> line.getLastReceivedOn() == null
                    && line.getReceivedQuantity() != null && line.getReceivedQuantity() > 0);
            if (!missing) {
                continue;
            }
            ledger.lastReceiptDate(order.getId()).ifPresent(date -> dates.put(order.getId(), date));
        }
        return dates;
    }

    private static Money returnTotal(VendorReturn vendorReturn) {
        MoneyTotals totals = new MoneyTotals();
        vendorReturn.getLines().forEach(line -> totals.add(line.getUnitCost().times(line.getQuantity())));
        return totals.values().stream().findFirst().orElse(null);
    }

    private Supplier requireSupplier(Long id) {
        return suppliers.findById(id).orElseThrow(() -> new DomainException("Proveedor no existe"));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }
}
