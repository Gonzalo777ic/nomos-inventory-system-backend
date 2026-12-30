package com.valeerp.catalog.csv;

import com.valeerp.catalog.CatalogProductDtos.MoneyDto;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

public final class CatalogCsvDtos {

    private CatalogCsvDtos() {
    }

    public enum Action {
        CREATE,
        UPDATE,
        INVALID
    }

    public record CsvRequest(@NotBlank String content) {
    }

    public record CsvFile(String fileName, String content) {
    }

    public record Column(String header, boolean required) {
    }

    public record Format(List<Column> columns, int maxRows, int maxChars) {
    }

    public record Row(
            int line,
            String sku,
            String name,
            String brand,
            String category,
            String unit,
            MoneyDto listPrice,
            Action action,
            List<String> errors
    ) {
    }

    public record Preview(int total, int toCreate, int toUpdate, int invalid, List<Row> rows) {
    }

    public record ImportResult(int created, int updated, int skipped, List<Row> skippedRows) {
    }
}
