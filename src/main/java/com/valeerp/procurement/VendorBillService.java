package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.procurement.TaxRateCatalogPort.TaxRateRef;
import com.valeerp.procurement.VendorBillDtos.CreateVendorBillRequest;
import com.valeerp.procurement.VendorBillDtos.LineRequest;
import com.valeerp.procurement.VendorBillDtos.VendorBillLineResponse;
import com.valeerp.procurement.VendorBillDtos.PayVendorBillRequest;
import com.valeerp.procurement.VendorBillDtos.VendorBillResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class VendorBillService {

    private final VendorBillRepository vendorBillRepository;
    private final VendorBillAccountingPort accountingPort;
    private final TaxRateCatalogPort taxRates;
    private final PaymentMethodCatalogPort paymentMethods;
    private final ProcurementProperties properties;

    public VendorBillService(VendorBillRepository vendorBillRepository,
                             VendorBillAccountingPort accountingPort,
                             TaxRateCatalogPort taxRates,
                             PaymentMethodCatalogPort paymentMethods,
                             ProcurementProperties properties) {
        this.properties = properties;
        this.paymentMethods = paymentMethods;
        this.vendorBillRepository = vendorBillRepository;
        this.accountingPort = accountingPort;
        this.taxRates = taxRates;
    }

    public List<TaxRateRef> taxRates() {
        return taxRates.listActive();
    }

    @Transactional(readOnly = true)
    public List<VendorBillResponse> list() {
        return vendorBillRepository.findAllWithLines().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public VendorBillResponse get(Long id) {
        return toResponse(require(id));
    }

    @Transactional
    public VendorBillResponse create(CreateVendorBillRequest request) {
        VendorBill bill = VendorBill.draft(
                request.supplierId(),
                request.documentNumber(),
                request.billDate(),
                request.purchaseOrderId());
        bill.scheduleDue(request.dueDate() == null ? bill.dueDateOr(properties.getDefaultCreditDays()) : request.dueDate());
        for (LineRequest line : request.lines()) {
            bill.addLine(line.productId(), line.description(), line.quantity(), line.unitPrice());
        }
        TaxRateRef tax = taxRates.require(request.taxRateId());
        bill.applyTaxRate(tax.id(), tax.name(), tax.rate());
        return toResponse(vendorBillRepository.save(bill));
    }

    @Transactional
    public VendorBillResponse post(Long id) {
        VendorBill bill = require(id);
        vendorBillRepository.save(bill);
        bill.post(accountingPort);
        return toResponse(vendorBillRepository.save(bill));
    }

    @Transactional
    public VendorBillResponse markPaid(Long id, PayVendorBillRequest request) {
        VendorBill bill = require(id);
        if (request.paymentMethodId() != null) {
            PaymentMethodCatalogPort.PaymentMethodRef method = paymentMethods.require(request.paymentMethodId());
            if (method.requiresReference() && (request.reference() == null || request.reference().isBlank())) {
                throw new DomainException("El método de pago exige referencia");
            }
        }
        bill.markPaid(request.paymentMethodId(), request.reference());
        accountingPort.recordPayment(bill);
        return toResponse(vendorBillRepository.save(bill));
    }

    @Transactional
    public VendorBillResponse cancel(Long id) {
        VendorBill bill = require(id);
        boolean posted = bill.getStatus() == VendorBillStatus.CONTABILIZADA;
        bill.cancel();
        if (posted) {
            accountingPort.cancelEntry(bill);
        }
        return toResponse(vendorBillRepository.save(bill));
    }

    public List<PaymentMethodCatalogPort.PaymentMethodRef> paymentMethods() {
        return paymentMethods.listActive();
    }

    private VendorBill require(Long id) {
        return vendorBillRepository.findByIdWithLines(id)
                .orElseThrow(() -> new DomainException("Factura de proveedor no encontrada"));
    }

    private VendorBillResponse toResponse(VendorBill bill) {
        List<VendorBillLineResponse> lines = bill.getLines().stream()
                .map(line -> new VendorBillLineResponse(
                        line.getId(),
                        line.getProductId(),
                        line.getDescription(),
                        line.getQuantity(),
                        line.getUnitPrice(),
                        line.lineTotal()))
                .toList();
        return new VendorBillResponse(
                bill.getId(),
                bill.getSupplierId(),
                bill.getPurchaseOrderId(),
                bill.getDocumentNumber(),
                bill.getBillDate(),
                bill.getStatus().name(),
                bill.getUntaxedAmount(),
                bill.getTaxAmount(),
                bill.getTotalAmount(),
                bill.getAccountingStubRef(),
                lines,
                bill.getTaxRateId(),
                bill.getTaxRateName(),
                bill.getTaxRate(),
                bill.getPaymentMethodId(),
                bill.getPaymentReference(),
                bill.dueDateOr(properties.getDefaultCreditDays()));
    }
}
