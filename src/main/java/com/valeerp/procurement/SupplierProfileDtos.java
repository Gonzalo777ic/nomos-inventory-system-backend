package com.valeerp.procurement;

import com.valeerp.kernel.Money;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public final class SupplierProfileDtos {

    private SupplierProfileDtos() {
    }

    public record SupplierView(Long id, String name, String taxId, String email, String phone, String address,
                               String contactName, String standing, String currencyCode) {
    }

    public record HistoryEntry(Long orderId, LocalDate orderDate, LocalDate deliveryDate, String status,
                               Money total, int lineCount) {
    }

    public record Balance(List<Money> outstanding, List<Money> draftBills, List<Money> paid, List<Money> purchased,
                          int outstandingBills) {
    }

    public enum DocumentType { BILL, RETURN, AGREEMENT }

    public record DocumentEntry(DocumentType type, Long id, String reference, LocalDate date, String status, Money amount) {
    }

    public record FileRequest(@NotNull SupplierFileKind kind, @NotBlank String title, String reference,
                              LocalDate issuedOn, LocalDate expiresOn, String url) {
    }

    public record FileView(Long id, SupplierFileKind kind, String kindLabel, String title, String reference,
                           LocalDate issuedOn, LocalDate expiresOn, boolean expired, String url) {
        static FileView of(SupplierFile file, LocalDate today) {
            return new FileView(file.getId(), file.getKind(), file.getKind().label(), file.getTitle(),
                    file.getReference(), file.getIssuedOn(), file.getExpiresOn(), file.isExpiredOn(today), file.getUrl());
        }
    }

    public record FileKindView(SupplierFileKind kind, String label) {
    }

    public record Profile(SupplierView supplier, Balance balance, SupplierKpis kpis, List<HistoryEntry> history,
                          List<DocumentEntry> documents, List<FileView> files, List<FileKindView> fileKinds,
                          boolean canRepeatLastPurchase) {
    }
}
