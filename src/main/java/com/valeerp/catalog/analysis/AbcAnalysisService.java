package com.valeerp.catalog.analysis;

import com.valeerp.integration.CatalogStockPort;
import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.analysis.AbcDtos.ClassSummary;
import com.valeerp.catalog.analysis.AbcDtos.Report;
import com.valeerp.catalog.analysis.AbcDtos.Row;
import com.valeerp.catalog.analysis.AbcPolicy.AbcClass;
import com.valeerp.catalog.analysis.AbcPolicy.Classification;
import com.valeerp.catalog.analysis.ProductSalesPort.ProductSales;
import com.valeerp.catalog.model.Product;
import com.valeerp.catalog.repository.ProductRepository;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AbcAnalysisService {

    private final ProductRepository productRepository;
    private final ProductSalesPort salesPort;
    private final CatalogStockPort stockPort;
    private final Clock clock;

    public AbcAnalysisService(ProductRepository productRepository, ProductSalesPort salesPort,
                              CatalogStockPort stockPort, Clock clock) {
        this.productRepository = productRepository;
        this.salesPort = salesPort;
        this.stockPort = stockPort;
        this.clock = clock;
    }

    public Report analyze(Integer requestedDays) {
        int days = AbcPolicy.periodDays(requestedDays);
        LocalDate today = AbcPolicy.today(clock);
        LocalDate toExclusive = today.plusDays(1);
        LocalDate from = toExclusive.minusDays(days);

        Map<Long, ProductSales> sales = salesPort.netSales(from, toExclusive).stream()
                .collect(Collectors.toMap(ProductSales::productId, Function.identity()));
        Map<Long, Integer> stock = stockPort.onHandByProduct();
        List<Product> products = productRepository.findAll().stream()
                .filter(product -> !product.isRetired())
                .toList();

        Map<Long, BigDecimal> salesValues = new HashMap<>();
        Map<Long, BigDecimal> turnoverValues = new HashMap<>();
        for (Product product : products) {
            ProductSales sold = salesOf(sales, product.getId());
            salesValues.put(product.getId(), sold.amount().amount());
            if (tracks(product)) {
                turnoverValues.put(product.getId(),
                        AbcPolicy.turnoverRank(sold.units(), stock.getOrDefault(product.getId(), 0)));
            }
        }
        Map<Long, Classification> salesClasses = AbcPolicy.classify(salesValues);
        Map<Long, Classification> turnoverClasses = AbcPolicy.classify(turnoverValues);
        Map<Long, Integer> turnoverPositions = new HashMap<>();
        turnoverValues.entrySet().stream()
                .sorted(Comparator.<Map.Entry<Long, BigDecimal>, BigDecimal>comparing(Map.Entry::getValue)
                        .reversed().thenComparing(Map.Entry::getKey))
                .forEach(entry -> turnoverPositions.put(entry.getKey(), turnoverPositions.size() + 1));

        List<Row> rows = new ArrayList<>();
        Money total = Money.zero(AbcPolicy.CURRENCY);
        for (Product product : products) {
            Long id = product.getId();
            ProductSales sold = salesOf(sales, id);
            Classification bySales = salesClasses.get(id);
            Classification byTurnover = turnoverClasses.get(id);
            Integer onHand = byTurnover == null ? null : stock.getOrDefault(id, 0);
            if (!sold.amount().isNegative()) {
                total = total.plus(sold.amount());
            }
            rows.add(new Row(id, product.getSku(), product.getName(), sold.units(), money(sold.amount()),
                    bySales.abcClass(), bySales.sharePercent(), bySales.cumulativePercent(),
                    onHand,
                    onHand == null ? null : AbcPolicy.turnover(sold.units(), onHand),
                    onHand != null && onHand <= 0 && sold.units() > 0,
                    turnoverPositions.get(id),
                    byTurnover == null ? null : byTurnover.abcClass(),
                    byTurnover == null ? null : byTurnover.cumulativePercent()));
        }
        rows.sort(Comparator.comparing((Row row) -> row.sales().amount()).reversed().thenComparing(Row::productId));
        return new Report(days, AbcPolicy.PERIOD_DAYS, from, today, AbcPolicy.A_LIMIT, AbcPolicy.B_LIMIT,
                money(total), summaries(rows, total), rows);
    }

    private static List<ClassSummary> summaries(List<Row> rows, Money total) {
        List<ClassSummary> result = new ArrayList<>();
        for (AbcClass abcClass : AbcClass.values()) {
            int salesProducts = 0;
            int turnoverProducts = 0;
            Money amount = Money.zero(AbcPolicy.CURRENCY);
            for (Row row : rows) {
                if (row.salesClass() == abcClass) {
                    salesProducts++;
                    if (row.sales().amount().signum() > 0) {
                        amount = amount.plus(Money.of(row.sales().amount(), row.sales().currency()));
                    }
                }
                if (row.turnoverClass() == abcClass) {
                    turnoverProducts++;
                }
            }
            result.add(new ClassSummary(abcClass, salesProducts, money(amount),
                    AbcPolicy.percent(amount.amount(), total.amount()), turnoverProducts));
        }
        return result;
    }

    private static ProductSales salesOf(Map<Long, ProductSales> sales, Long id) {
        ProductSales found = sales.get(id);
        return found != null ? found : new ProductSales(id, 0, Money.zero(AbcPolicy.CURRENCY));
    }

    private static boolean tracks(Product product) {
        return product.getProductType() == null || product.getProductType().tracksInventory();
    }

    private static MoneyDto money(Money money) {
        return new MoneyDto(money.amount(), money.currencyCode());
    }
}
