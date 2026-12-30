package com.valeerp.catalog.csv;

import com.valeerp.catalog.CatalogProductService;
import com.valeerp.catalog.browse.CatalogBrowseRepository;
import com.valeerp.catalog.csv.CatalogCsvDtos.Action;
import com.valeerp.catalog.csv.CatalogCsvDtos.Column;
import com.valeerp.catalog.csv.CatalogCsvDtos.CsvFile;
import com.valeerp.catalog.csv.CatalogCsvDtos.Format;
import com.valeerp.catalog.csv.CatalogCsvDtos.ImportResult;
import com.valeerp.catalog.csv.CatalogCsvDtos.Preview;
import com.valeerp.catalog.csv.CatalogCsvDtos.Row;
import com.valeerp.catalog.csv.CatalogCsvValidator.Validated;
import com.valeerp.catalog.pricing.PriceChangeSource;
import com.valeerp.catalog.model.Product;
import com.valeerp.kernel.DomainException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class CatalogCsvService {

    private final CatalogBrowseRepository repository;
    private final CatalogProductService productService;

    public CatalogCsvService(CatalogBrowseRepository repository, CatalogProductService productService) {
        this.repository = repository;
        this.productService = productService;
    }

    public Format format() {
        List<Column> columns = Arrays.stream(CatalogCsvColumn.values())
                .map(column -> new Column(column.header(), column.required()))
                .toList();
        return new Format(columns, CatalogCsvPolicy.MAX_ROWS, CatalogCsvPolicy.MAX_CHARS);
    }

    public CsvFile template() {
        return new CsvFile(CatalogCsvPolicy.TEMPLATE_FILE, CsvCodec.write(List.of(headers())));
    }

    @Transactional(readOnly = true)
    public CsvFile export() {
        CatalogCsvContext context = context();
        List<List<String>> rows = new ArrayList<>();
        rows.add(headers());
        for (Product product : context.products) {
            rows.add(List.of(
                    product.getSku(),
                    product.getName(),
                    name(product.getProductType()),
                    product.getBarcode() == null ? "" : product.getBarcode(),
                    context.brands.name(product.getBrandId()),
                    context.categories.name(product.getCategoryId()),
                    context.units.name(product.getUnitOfMeasureId()),
                    product.getListPrice().amount().toPlainString(),
                    product.getListPrice().currencyCode(),
                    product.getMinStockThreshold() == null ? "" : product.getMinStockThreshold().toString(),
                    name(product.getCostingMethod()),
                    product.getStandardCost() == null ? "" : product.getStandardCost().amount().toPlainString()));
        }
        return new CsvFile(CatalogCsvPolicy.EXPORT_FILE, CsvCodec.write(rows));
    }

    @Transactional(readOnly = true)
    public Preview preview(String content) {
        List<Row> rows = validate(content).stream().map(Validated::row).toList();
        return new Preview(rows.size(), count(rows, Action.CREATE), count(rows, Action.UPDATE),
                count(rows, Action.INVALID), rows);
    }

    /** Aplica en una sola transacción las filas válidas y devuelve las omitidas. */
    @Transactional
    public ImportResult importRows(String content) {
        List<Validated> validated = validate(content);
        if (validated.stream().noneMatch(Validated::valid)) {
            throw new DomainException("El archivo no tiene filas válidas para importar");
        }
        int created = 0;
        int updated = 0;
        List<Row> skipped = new ArrayList<>();
        for (Validated item : validated) {
            if (!item.valid()) {
                skipped.add(item.row());
            } else if (item.productId() == null) {
                productService.create(item.request(), PriceChangeSource.CSV_IMPORT);
                created++;
            } else {
                productService.update(item.productId(), item.asUpdate(), PriceChangeSource.CSV_IMPORT);
                updated++;
            }
        }
        return new ImportResult(created, updated, skipped.size(), skipped);
    }

    private List<Validated> validate(String content) {
        if (content == null || content.isBlank()) {
            throw new DomainException("El archivo CSV está vacío");
        }
        if (content.length() > CatalogCsvPolicy.MAX_CHARS) {
            throw new DomainException("El archivo CSV es demasiado grande");
        }
        List<CsvCodec.Record> records = CsvCodec.parse(content);
        if (records.size() < 2) {
            throw new DomainException("El archivo CSV debe tener cabecera y al menos una fila");
        }
        if (records.size() - 1 > CatalogCsvPolicy.MAX_ROWS) {
            throw new DomainException("El archivo supera el máximo de " + CatalogCsvPolicy.MAX_ROWS + " filas");
        }
        List<String> header = records.get(0).cells();
        Map<CatalogCsvColumn, Integer> positions = new EnumMap<>(CatalogCsvColumn.class);
        for (int i = 0; i < header.size(); i++) {
            int index = i;
            CatalogCsvColumn.of(header.get(i)).ifPresent(column -> {
                if (positions.putIfAbsent(column, index) != null) {
                    throw new DomainException("La columna " + column.header() + " está repetida");
                }
            });
        }
        List<String> missing = Arrays.stream(CatalogCsvColumn.values())
                .filter(column -> column.required() && !positions.containsKey(column))
                .map(CatalogCsvColumn::header)
                .toList();
        if (!missing.isEmpty()) {
            throw new DomainException("Faltan columnas obligatorias: " + String.join(", ", missing));
        }
        CatalogCsvValidator validator = new CatalogCsvValidator(context(), positions, header.size());
        return records.subList(1, records.size()).stream().map(validator::validate).toList();
    }

    private CatalogCsvContext context() {
        return new CatalogCsvContext(repository.products(), repository.variants(), repository.brands(),
                repository.categories(), repository.units());
    }

    private static List<String> headers() {
        return Arrays.stream(CatalogCsvColumn.values()).map(CatalogCsvColumn::header).toList();
    }

    private static int count(List<Row> rows, Action action) {
        return (int) rows.stream().filter(row -> row.action() == action).count();
    }

    private static String name(Enum<?> value) {
        return value == null ? "" : value.name();
    }
}
