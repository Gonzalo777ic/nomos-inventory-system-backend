package com.valeerp.kernel.company;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Compañías con datos en este servicio, para los procesos en segundo plano. */
@Component
public class CompanyDirectory {

    private final JdbcTemplate jdbc;

    public CompanyDirectory(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Long> known() {
        Set<Long> companies = new LinkedHashSet<>();
        companies.add(CompanyContext.defaultCompany());
        companies.addAll(jdbc.queryForList("""
                SELECT company_id FROM warehouses WHERE company_id IS NOT NULL
                UNION SELECT company_id FROM products WHERE company_id IS NOT NULL
                UNION SELECT company_id FROM suppliers WHERE company_id IS NOT NULL
                UNION SELECT company_id FROM outbox_messages WHERE company_id IS NOT NULL
                UNION SELECT company_id FROM document_stock_reservations WHERE company_id IS NOT NULL
                """, Long.class));
        return List.copyOf(companies);
    }
}
