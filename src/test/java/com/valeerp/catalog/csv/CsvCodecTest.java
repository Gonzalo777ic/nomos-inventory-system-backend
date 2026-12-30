package com.valeerp.catalog.csv;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvCodecTest {

    @Test
    void roundTripsQuotedAndGuardedCells() {
        List<String> row = List.of("A-1", "Caja, \"grande\"", "=1+1", "");
        assertEquals(row, CsvCodec.parse(CsvCodec.write(List.of(row))).get(0).cells());
    }

    @Test
    void acceptsSemicolonAndKeepsLineNumbers() {
        List<CsvCodec.Record> records = CsvCodec.parse("sku;nombre\r\n\r\nA-1;Mesa\r\n");
        assertEquals(2, records.size());
        assertEquals(3, records.get(1).line());
        assertEquals(List.of("A-1", "Mesa"), records.get(1).cells());
    }
}
