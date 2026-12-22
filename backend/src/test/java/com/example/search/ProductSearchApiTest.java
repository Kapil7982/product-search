package com.example.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** Runs the real app (controller, service, SQL) against the full 50,007-row seed. */
@SpringBootTest
@AutoConfigureMockMvc
class ProductSearchApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void seedsTheFullDataset() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM products", Long.class)).isEqualTo(50_007L);
    }

    @Test // A3
    void prefixSearchIsTrimmedCaseInsensitiveOrderedAndExcludesInactive() throws Exception {
        mvc.perform(get("/api/products/search").param("q", " ALPHA ").param("category", "TOOLS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-001", "FIX-002", "FIX-003")))
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test // A4
    void specialCharactersAreLiteralNotPatterns() throws Exception {
        mvc.perform(get("/api/products/search").param("q", "A+B"))
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-005")));
        mvc.perform(get("/api/products/search").param("q", ".*"))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.items").value(empty()));
        mvc.perform(get("/api/products/search").param("q", "%"))
                .andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/products/search").param("q", "_"))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test // A5
    void categoryFilterCombinesWithQuery() throws Exception {
        mvc.perform(get("/api/products/search").param("q", "alpha").param("category", "OFFICE"))
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-007")));
    }

    @Test // A6
    void paginatesWithExactTotals() throws Exception {
        mvc.perform(search("0"))
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-001", "FIX-002")))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(search("1"))
                .andExpect(jsonPath("$.items[*].id").value(contains("FIX-003")));
        mvc.perform(search("2"))
                .andExpect(jsonPath("$.items").value(empty()))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void returnsOnlyPublicFields() throws Exception {
        mvc.perform(get("/api/products/search").param("q", "alpha drill").param("size", "1"))
                .andExpect(jsonPath("$.items[0].id").value("FIX-001"))
                .andExpect(jsonPath("$.items[0].name").value("Alpha Drill"))
                .andExpect(jsonPath("$.items[0].category").value("TOOLS"))
                .andExpect(jsonPath("$.items[0].priceCents").value(10000))
                .andExpect(jsonPath("$.items[0]", not(hasKey("active"))))
                .andExpect(jsonPath("$.items[0]", not(hasKey("nameKey"))));
    }

    @Test
    void blankQueryReturnsAllActiveProducts() throws Exception {
        long active = jdbc.queryForObject("SELECT COUNT(*) FROM products WHERE active", Long.class);
        mvc.perform(get("/api/products/search").param("q", "   "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(active))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.items.length()").value(20));
    }

    @Test // A7
    void noMatchesGivesZeroTotals() throws Exception {
        mvc.perform(get("/api/products/search").param("q", "zzz-nothing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @ParameterizedTest(name = "{0}={1} -> 400") // A5, A7
    @CsvSource({"category,TO", "page,-1", "page,1001", "size,0", "size,101", "size,abc"})
    void invalidParametersReturn400(String name, String value) throws Exception {
        mvc.perform(get("/api/products/search").param(name, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isString());
    }

    @Test // A7
    void queryOver80CharactersReturns400() throws Exception {
        mvc.perform(get("/api/products/search").param("q", "a".repeat(81)))
                .andExpect(status().isBadRequest());
    }

    @Test // A8: the search predicates are answered from the composite indexes, not a table scan.
    void searchQueriesUseTheCompositeIndexes() {
        String broad = plan("EXPLAIN SELECT id FROM products WHERE active = TRUE AND name_key LIKE 'item%' ESCAPE '\\'"
                + " ORDER BY name_key, id LIMIT 20");
        String filtered = plan("EXPLAIN SELECT id FROM products WHERE active = TRUE AND category = 'TOOLS'"
                + " AND name_key LIKE 'alpha%' ESCAPE '\\' ORDER BY name_key, id LIMIT 20");
        assertThat(broad).containsIgnoringCase("IDX_PRODUCTS_ACTIVE_NAME");
        assertThat(filtered).containsIgnoringCase("IDX_PRODUCTS_ACTIVE_CAT_NAME");
    }

    private String plan(String sql) {
        return jdbc.queryForObject(sql, String.class);
    }

    private static org.springframework.test.web.servlet.RequestBuilder search(String page) {
        return get("/api/products/search").param("q", "alpha").param("category", "TOOLS")
                .param("size", "2").param("page", page);
    }
}
