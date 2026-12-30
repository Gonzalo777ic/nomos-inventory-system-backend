package com.valeerp.inventory.service;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ValeErpInventoryApplicationTests extends IntegrationTestSupport {

    @Test
    void contextLoads() {
        assertEquals(COMPANY_ID, CompanyContext.defaultCompany());
    }

}
