package com.valeerp.procurement;

import com.valeerp.kernel.Money;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Política de abastecimiento cargada desde entorno/configuración.
 */
@ConfigurationProperties(prefix = "valeerp.procurement")
public class ProcurementProperties {

    private int defaultLeadDays = 7;
    private int defaultCreditDays = 30;

    public int getDefaultCreditDays() {
        return defaultCreditDays;
    }

    public void setDefaultCreditDays(int defaultCreditDays) {
        this.defaultCreditDays = defaultCreditDays;
    }
    private BigDecimal approvalThresholdAmount = new BigDecimal("5000.00");
    private String approvalThresholdCurrency = "PEN";
    private String defaultVoucherCode = "01";
    private String defaultPaymentTermCode = "CONTADO";
    private String defaultTaxKind = "IGV";

    public String getDefaultVoucherCode() {
        return defaultVoucherCode;
    }

    public void setDefaultVoucherCode(String defaultVoucherCode) {
        this.defaultVoucherCode = defaultVoucherCode;
    }

    public String getDefaultPaymentTermCode() {
        return defaultPaymentTermCode;
    }

    public void setDefaultPaymentTermCode(String defaultPaymentTermCode) {
        this.defaultPaymentTermCode = defaultPaymentTermCode;
    }

    public String getDefaultTaxKind() {
        return defaultTaxKind;
    }

    public void setDefaultTaxKind(String defaultTaxKind) {
        this.defaultTaxKind = defaultTaxKind;
    }

    public int getDefaultLeadDays() {
        return defaultLeadDays;
    }

    public void setDefaultLeadDays(int defaultLeadDays) {
        this.defaultLeadDays = defaultLeadDays;
    }

    public BigDecimal getApprovalThresholdAmount() {
        return approvalThresholdAmount;
    }

    public void setApprovalThresholdAmount(BigDecimal approvalThresholdAmount) {
        this.approvalThresholdAmount = approvalThresholdAmount;
    }

    public String getApprovalThresholdCurrency() {
        return approvalThresholdCurrency;
    }

    public void setApprovalThresholdCurrency(String approvalThresholdCurrency) {
        this.approvalThresholdCurrency = approvalThresholdCurrency;
    }

    private List<ApprovalLevelSeed> approvalLevels = new ArrayList<>();
    private int matchQuantityTolerance;
    private BigDecimal matchPriceTolerancePercent = BigDecimal.ZERO;

    public List<ApprovalLevelSeed> getApprovalLevels() {
        return approvalLevels;
    }

    public void setApprovalLevels(List<ApprovalLevelSeed> approvalLevels) {
        this.approvalLevels = approvalLevels;
    }

    public int getMatchQuantityTolerance() {
        return matchQuantityTolerance;
    }

    public void setMatchQuantityTolerance(int matchQuantityTolerance) {
        this.matchQuantityTolerance = matchQuantityTolerance;
    }

    public BigDecimal getMatchPriceTolerancePercent() {
        return matchPriceTolerancePercent;
    }

    public void setMatchPriceTolerancePercent(BigDecimal matchPriceTolerancePercent) {
        this.matchPriceTolerancePercent = matchPriceTolerancePercent;
    }

    public static class ApprovalLevelSeed {
        private String name;
        private BigDecimal threshold;
        private PurchaseApproverRole role;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public BigDecimal getThreshold() { return threshold; }
        public void setThreshold(BigDecimal threshold) { this.threshold = threshold; }
        public PurchaseApproverRole getRole() { return role; }
        public void setRole(PurchaseApproverRole role) { this.role = role; }
    }

    public Money approvalThreshold() {
        return Money.of(approvalThresholdAmount, approvalThresholdCurrency);
    }
}
