package com.valeerp.catalog.analysis;

import com.valeerp.catalog.analysis.AbcPolicy.AbcClass;
import com.valeerp.catalog.analysis.AbcPolicy.Classification;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AbcPolicyTest {

    @Test
    void classifiesByCumulativeShare() {
        Map<Long, Classification> result = AbcPolicy.classify(Map.of(
                1L, new BigDecimal("80"),
                2L, new BigDecimal("15"),
                3L, new BigDecimal("5"),
                4L, BigDecimal.ZERO));
        assertEquals(AbcClass.A, result.get(1L).abcClass());
        assertEquals(AbcClass.B, result.get(2L).abcClass());
        assertEquals(AbcClass.C, result.get(3L).abcClass());
        assertEquals(AbcClass.C, result.get(4L).abcClass());
    }

    @Test
    void turnoverNeedsStock() {
        assertEquals(new BigDecimal("2.50"), AbcPolicy.turnover(10, 4));
        assertNull(AbcPolicy.turnover(10, 0));
    }
}
