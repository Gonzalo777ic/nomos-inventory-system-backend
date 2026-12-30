package com.valeerp.demo.scenario;

import com.valeerp.catalog.model.UomCategory;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.util.List;

/** Datos del escenario de demostración descrito en valeerp-docs/demo-data.md. */
final class DemoScenarioData {

    static final String BRANCH_CODE = "DEMO-LIM";
    static final String BRANCH_NAME = "Sucursal Demo Lima";
    static final String WAREHOUSE_CODE = "ALM-DEMO";
    static final String WAREHOUSE_NAME = "Almacén Demo Lima";
    static final String ADDRESS = "Av. Argentina 1500, Cercado de Lima";
    static final String BUSINESS_UNIT_CODE = "DEMO-FERRETERIA";
    static final String BUSINESS_UNIT_NAME = "Ferretería Demo";

    static final String ORDER_REFERENCE = "DEMO-OC-001";
    static final String BILL_NUMBER = "DEMO-F001-0001";
    static final String RECEIPT_DOCUMENT = "GR";
    static final String RECEIPT_SERIES = "DEMO";
    static final String RECEIPT_NUMBER = "0001";
    static final String RECEIPT_CONDITION_CODE = "TOTAL";
    static final String RECEIPT_CONDITION_NAME = "Recepción total requerida";
    static final String VOUCHER_NAME = "Factura Electrónica";
    static final String PAYMENT_TERM_NAME = "Contado";
    static final String NOTES = "Escenario de demostración ValeERP";
    static final int MIN_STOCK = 5;

    private DemoScenarioData() {
    }

    enum Category {
        TOOLS("Herramientas Demo"),
        ELECTRICAL("Electricidad Demo"),
        PAINT("Pinturas Demo"),
        PLUMBING("Gasfitería Demo");

        final String label;

        Category(String label) {
            this.label = label;
        }
    }

    enum Brand {
        FORJA("DEMO-FORJA", "Forja Andina Demo"),
        LUZ("DEMO-LUZ", "Luz del Sur Demo"),
        COLOR("DEMO-COLOR", "Color Perú Demo");

        final String code;
        final String label;

        Brand(String code, String label) {
            this.code = code;
            this.label = label;
        }
    }

    enum Unit {
        UNIT("DEMO-UND", "Unidad Demo", UomCategory.UNIT),
        METER("DEMO-M", "Metro Demo", UomCategory.LENGTH),
        GALLON("DEMO-GAL", "Galón Demo", UomCategory.VOLUME);

        final String abbreviation;
        final String label;
        final UomCategory category;

        Unit(String abbreviation, String label, UomCategory category) {
            this.abbreviation = abbreviation;
            this.label = label;
            this.category = category;
        }
    }

    record Item(String sku, String name, Category category, Brand brand, Unit unit, int quantity,
                Money cost, Money price) {
        String lot() {
            return "L-" + sku;
        }
    }

    record Vendor(String code, String taxId, String name, String email, String phone, String address,
                  String contact) {
    }

    static final Vendor PRIMARY_VENDOR = new Vendor("DEMO-PROV-01", "20999900012",
            "Demo Distribuidora Ferretera S.A.C.", "ventas@demo-ferretera.test", "014001001",
            "Av. Colonial 2200, Lima", "Rosa Quispe");
    static final Vendor SECONDARY_VENDOR = new Vendor("DEMO-PROV-02", "20999900021",
            "Demo Suministros del Pacífico S.A.C.", "pedidos@demo-pacifico.test", "014002002",
            "Av. Venezuela 3100, Lima", "Luis Huamán");

    static List<Vendor> vendors() {
        return List.of(PRIMARY_VENDOR, SECONDARY_VENDOR);
    }

    static List<Item> items() {
        return List.of(
                item("DEMO-001", "Martillo de uña 16 oz", Category.TOOLS, Brand.FORJA, Unit.UNIT, 40, "18.50", "32.90"),
                item("DEMO-002", "Juego de destornilladores x6", Category.TOOLS, Brand.FORJA, Unit.UNIT, 30, "22.00", "39.90"),
                item("DEMO-003", "Taladro percutor 650 W", Category.TOOLS, Brand.FORJA, Unit.UNIT, 20, "145.00", "229.00"),
                item("DEMO-004", "Foco LED 12 W", Category.ELECTRICAL, Brand.LUZ, Unit.UNIT, 50, "9.80", "16.90"),
                item("DEMO-005", "Pintura látex blanca", Category.PAINT, Brand.COLOR, Unit.GALLON, 25, "48.00", "79.90"),
                item("DEMO-006", "Cable eléctrico 14 AWG", Category.ELECTRICAL, Brand.LUZ, Unit.METER, 100, "2.40", "4.50"),
                item("DEMO-007", "Tubo PVC 1/2 pulgada x 5 m", Category.PLUMBING, Brand.FORJA, Unit.UNIT, 60, "12.00", "21.50"),
                item("DEMO-008", "Amoladora angular 4 1/2 pulgadas", Category.TOOLS, Brand.FORJA, Unit.UNIT, 15, "210.00", "329.00"));
    }

    private static Item item(String sku, String name, Category category, Brand brand, Unit unit, int quantity,
                             String cost, String price) {
        return new Item(sku, name, category, brand, unit, quantity,
                Money.pen(new BigDecimal(cost)), Money.pen(new BigDecimal(price)));
    }
}
