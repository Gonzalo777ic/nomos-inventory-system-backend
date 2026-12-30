package com.valeerp.catalog.csv;

import com.valeerp.catalog.CatalogProductDtos.CreateProductRequest;
import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import com.valeerp.catalog.CatalogProductDtos.UpdateProductRequest;
import com.valeerp.catalog.model.CostingMethod;
import com.valeerp.catalog.model.ProductType;
import com.valeerp.catalog.csv.CatalogCsvContext.MasterIndex;
import com.valeerp.catalog.csv.CatalogCsvDtos.Action;
import com.valeerp.catalog.csv.CatalogCsvDtos.Row;
import com.valeerp.catalog.model.Product;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Valida cada fila del CSV y acumula todos sus errores. */
final class CatalogCsvValidator {

    private static final Pattern DECIMAL = Pattern.compile("-?\\d{1,15}([.,]\\d+)?");
    private static final Pattern INTEGER = Pattern.compile("-?\\d{1,9}");
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Za-z]{3}");

    record Validated(Row row, Long productId, CreateProductRequest request) {
        boolean valid() {
            return row.action() != Action.INVALID;
        }

        UpdateProductRequest asUpdate() {
            CreateProductRequest r = request;
            return new UpdateProductRequest(r.sku(), r.name(), r.productType(), r.barcode(), r.brandId(),
                    r.categoryId(), r.unitOfMeasureId(), r.listPriceAmount(), r.listPriceCurrency(),
                    r.minStockThreshold(), r.costingMethod(), r.standardCostAmount(), r.standardCostCurrency());
        }
    }

    private final CatalogCsvContext context;
    private final Map<CatalogCsvColumn, Integer> positions;
    private final int width;
    private final Set<String> seenSkus = new HashSet<>();
    private final Set<String> seenBarcodes = new HashSet<>();

    CatalogCsvValidator(CatalogCsvContext context, Map<CatalogCsvColumn, Integer> positions, int width) {
        this.context = context;
        this.positions = positions;
        this.width = width;
    }

    Validated validate(CsvCodec.Record record) {
        Cells cells = new Cells(record.cells());
        List<String> errors = new ArrayList<>();
        int size = record.cells().size();
        if (size > width && record.cells().subList(width, size).stream().anyMatch(cell -> !cell.isEmpty())) {
            errors.add("La fila tiene " + record.cells().size() + " columnas y se esperaban " + width);
        }

        String sku = text(cells, CatalogCsvColumn.SKU, CatalogCsvPolicy.SKU_MAX, errors).toUpperCase(Locale.ROOT);
        String name = text(cells, CatalogCsvColumn.NAME, CatalogCsvPolicy.NAME_MAX, errors);
        Product existing = context.productsBySku.get(sku);
        if (!sku.isEmpty()) {
            if (!seenSkus.add(sku)) {
                errors.add("El SKU " + sku + " está repetido en el archivo");
            }
            if (context.variantSkus.contains(sku)) {
                errors.add("El SKU " + sku + " pertenece a una variante");
            }
        }

        ProductType type = type(cells, existing, errors);
        String barcode = barcode(cells, existing, errors);
        Long brandId = master(cells, CatalogCsvColumn.BRAND, context.brands, errors);
        Long categoryId = master(cells, CatalogCsvColumn.CATEGORY, context.categories, errors);
        Long unitId = master(cells, CatalogCsvColumn.UNIT, context.units, errors);
        Currency currency = currency(cells, existing, errors);
        Money price = amount(cells, CatalogCsvColumn.LIST_PRICE, currency, errors);
        Integer minStock = minStock(cells, existing, errors);
        CostingMethod costing = costing(cells, errors);
        Money cost = amount(cells, CatalogCsvColumn.STANDARD_COST, currency, errors);

        Action action = !errors.isEmpty() ? Action.INVALID : existing == null ? Action.CREATE : Action.UPDATE;
        Row row = new Row(record.line(), sku, name,
                cells.get(CatalogCsvColumn.BRAND), cells.get(CatalogCsvColumn.CATEGORY),
                cells.get(CatalogCsvColumn.UNIT),
                price == null ? null : new MoneyDto(price.amount(), price.currencyCode()),
                action, List.copyOf(errors));
        if (action == Action.INVALID) {
            return new Validated(row, null, null);
        }
        CreateProductRequest request = new CreateProductRequest(sku, name, type.name(), barcode, brandId,
                categoryId, unitId, price.amount(), price.currencyCode(), minStock, costing,
                cost == null ? null : cost.amount(), cost == null ? null : cost.currencyCode());
        return new Validated(row, existing == null ? null : existing.getId(), request);
    }

    private static String text(Cells cells, CatalogCsvColumn column, int max, List<String> errors) {
        String value = cells.get(column);
        if (value.isEmpty()) {
            if (column.required()) {
                errors.add(column.header() + " es obligatorio");
            }
        } else if (value.length() > max) {
            errors.add(column.header() + " supera los " + max + " caracteres");
        }
        return value;
    }

    private static Long master(Cells cells, CatalogCsvColumn column, MasterIndex index, List<String> errors) {
        String value = cells.get(column);
        if (value.isEmpty()) {
            errors.add(column.header() + " es obligatorio");
            return null;
        }
        Long id = index.resolve(value);
        if (id == null) {
            errors.add(column.header() + " «" + value + "» no existe");
        }
        return id;
    }

    private static ProductType type(Cells cells, Product existing, List<String> errors) {
        String value = cells.get(CatalogCsvColumn.TYPE);
        if (value.isEmpty()) {
            return existing == null || existing.getProductType() == null
                    ? ProductType.STORABLE : existing.getProductType();
        }
        try {
            return ProductType.parse(value);
        } catch (DomainException exception) {
            errors.add(exception.getMessage());
            return null;
        }
    }

    private String barcode(Cells cells, Product existing, List<String> errors) {
        if (!positions.containsKey(CatalogCsvColumn.BARCODE)) {
            return existing == null ? null : existing.getBarcode();
        }
        String value = text(cells, CatalogCsvColumn.BARCODE, CatalogCsvPolicy.BARCODE_MAX, errors);
        if (value.isEmpty()) {
            return null;
        }
        if (!seenBarcodes.add(value)) {
            errors.add("El código de barras " + value + " está repetido en el archivo");
        }
        Product owner = context.productsByBarcode.get(value);
        if (owner != null && (existing == null || !owner.getId().equals(existing.getId()))) {
            errors.add("El código de barras ya está en el producto " + owner.getSku());
        }
        if (context.variantBarcodes.contains(value)) {
            errors.add("El código de barras ya está en una variante");
        }
        return value;
    }

    private static Currency currency(Cells cells, Product existing, List<String> errors) {
        Currency expected = existing == null ? Currency.PEN : existing.getListPrice().currency();
        String value = cells.get(CatalogCsvColumn.CURRENCY);
        if (value.isEmpty()) {
            return expected;
        }
        if (!CURRENCY_CODE.matcher(value).matches()) {
            errors.add("moneda debe ser un código ISO de 3 letras");
            return expected;
        }
        Currency currency = Currency.of(value);
        if (existing != null && !currency.equals(expected)) {
            errors.add("La moneda del producto existente es " + expected.code());
            return expected;
        }
        return currency;
    }

    private static Money amount(Cells cells, CatalogCsvColumn column, Currency currency, List<String> errors) {
        String value = cells.get(column);
        if (value.isEmpty()) {
            if (column.required()) {
                errors.add(column.header() + " es obligatorio");
            }
            return null;
        }
        if (!DECIMAL.matcher(value).matches()) {
            errors.add(column.header() + " no es un número válido");
            return null;
        }
        BigDecimal number = new BigDecimal(value.replace(',', '.'));
        if (number.signum() < 0) {
            errors.add(column.header() + " no puede ser negativo");
            return null;
        }
        if (number.compareTo(CatalogCsvPolicy.MAX_AMOUNT) > 0) {
            errors.add(column.header() + " supera el máximo permitido");
            return null;
        }
        return Money.of(number, currency);
    }

    private static Integer minStock(Cells cells, Product existing, List<String> errors) {
        String value = cells.get(CatalogCsvColumn.MIN_STOCK);
        if (value.isEmpty()) {
            return existing == null ? 0 : existing.getMinStockThreshold();
        }
        if (!INTEGER.matcher(value).matches()) {
            errors.add("stock_minimo debe ser un número entero");
            return null;
        }
        int number = Integer.parseInt(value);
        if (number < 0) {
            errors.add("stock_minimo no puede ser negativo");
            return null;
        }
        return number;
    }

    private static CostingMethod costing(Cells cells, List<String> errors) {
        String value = cells.get(CatalogCsvColumn.COSTING);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return CostingMethod.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            errors.add("Método de costeo no soportado: " + value);
            return null;
        }
    }

    private final class Cells {
        private final List<String> values;

        private Cells(List<String> values) {
            this.values = values;
        }

        String get(CatalogCsvColumn column) {
            Integer index = positions.get(column);
            return index == null || index >= values.size() ? "" : values.get(index);
        }
    }
}
