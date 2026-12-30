package com.valeerp.procurement;

import com.valeerp.procurement.model.StreetType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.kernel.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.StandardEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SupplierIdentityLookupTest {

    private final SupplierIdentityLookup lookup = new SupplierIdentityLookup(
            new IdentityLookupProperties(),
            new StandardEnvironment(),
            new UbigeoDirectory()
    );

    @Test
    void conventionalRucNeedsPrefixAndCheckDigit() {
        assertTrue(SupplierDocumentPolicy.isConventionalRuc("20131312955"));
        assertFalse(SupplierDocumentPolicy.isConventionalRuc("20131312956"));
        assertFalse(SupplierDocumentPolicy.isConventionalRuc("12345"));
    }

    @Test
    void rucRequiresElevenDigits() {
        assertThrows(DomainException.class, () -> lookup.ruc("2010004721"));
    }

    @Test
    void dniRequiresEightDigits() {
        assertThrows(DomainException.class, () -> lookup.dni("1234567"));
    }

    @Test
    void dniWithoutKeyDoesNotCallTheProvider() {
        assertThrows(DomainException.class, () -> lookup.dni("12345678"));
    }

    @Test
    void fiscalAddressSplitsStreetAndDistrict() {
        FiscalAddressParser.Parsed parsed = FiscalAddressParser.parse("JR. CENTENARIO NRO 156 URB. LADERAS DE MELGAREJO");
        assertEquals(StreetType.JR, parsed.streetType());
        assertEquals("CENTENARIO", parsed.streetName());
        assertEquals("156", parsed.streetNumber());
        assertEquals("La Molina", new UbigeoDirectory().district("150114"));
    }

    @Test
    void readsTheOpenRucPayloadIntoTheSupplierForm() throws Exception {
        String payload = """
                {"ruc":"20100047218","razon_social":"BANCO DE CREDITO DEL PERU","estado":"ACTIVO","condicion":"HABIDO","direccion":"JR. CENTENARIO NRO 156 URB. LADERAS DE MELGAREJO","ubigeo":"150114"}
                """;
        SupplierIdentityLookup.RucView view = SupplierIdentityLookup.readRuc(
                "20100047218",
                new ObjectMapper().readTree(payload),
                new UbigeoDirectory()
        );
        assertEquals("BANCO DE CREDITO DEL PERU", view.name());
        assertEquals("JR", view.streetType());
        assertEquals("CENTENARIO", view.streetName());
        assertEquals("156", view.streetNumber());
        assertEquals("La Molina", view.district());
        assertEquals("ACTIVO", view.status());
    }
}
