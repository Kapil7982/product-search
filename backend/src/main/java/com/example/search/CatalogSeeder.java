package com.example.search;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Loads the deterministic dataset from the spec into the in-memory database:
 * 7 named fixtures plus N generated "Item nnnnnn" rows (every 17th generated row is inactive).
 */
@Component
public class CatalogSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);
    private static final String INSERT =
            "INSERT INTO products (id, name, name_key, category, price_cents, active) VALUES (?, ?, ?, ?, ?, ?)";
    private static final Category[] CATEGORIES = {Category.TOOLS, Category.OFFICE, Category.ELECTRONICS};

    private final JdbcTemplate jdbc;
    private final int generatedCount;

    public CatalogSeeder(JdbcTemplate jdbc, @Value("${catalog.seed.generated-count:50000}") int generatedCount) {
        this.jdbc = jdbc;
        this.generatedCount = generatedCount;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long existing = jdbc.queryForObject("SELECT COUNT(*) FROM products", Long.class);
        if (existing != null && existing > 0) {
            return;
        }
        List<Object[]> rows = new ArrayList<>(generatedCount + 7);
        rows.add(row("FIX-001", "Alpha Drill", Category.TOOLS, 10000, true));
        rows.add(row("FIX-002", "Alpha Drill", Category.TOOLS, 12000, true));
        rows.add(row("FIX-003", "Alpha Driver", Category.TOOLS, 9000, true));
        rows.add(row("FIX-004", "Alpha Hidden", Category.TOOLS, 5000, false));
        rows.add(row("FIX-005", "A+B Adapter", Category.ELECTRONICS, 7000, true));
        rows.add(row("FIX-006", "AB Adapter", Category.ELECTRONICS, 6000, true));
        rows.add(row("FIX-007", "Alpha Notebook", Category.OFFICE, 1300, true));
        for (int j = 0; j < generatedCount; j++) {
            String serial = String.format("%06d", j);
            rows.add(row("P" + serial, "Item " + serial, CATEGORIES[j % 3], 499 + (j % 500) * 25L, j % 17 != 0));
        }
        for (int i = 0; i < rows.size(); i += 1000) {
            jdbc.batchUpdate(INSERT, rows.subList(i, Math.min(i + 1000, rows.size())));
        }
        log.info("Seeded {} products", rows.size());
    }

    private static Object[] row(String id, String name, Category category, long priceCents, boolean active) {
        return new Object[] {id, name, name.toLowerCase(Locale.ROOT), category.name(), priceCents, active};
    }
}
