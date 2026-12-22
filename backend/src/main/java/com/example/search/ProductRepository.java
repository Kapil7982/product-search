package com.example.search;

import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Explicit SQL so the query shape is obvious and matches the indexes in schema.sql.
 * Filtering, sorting and paging all happen in the database; nothing is loaded into memory wholesale.
 */
@Repository
public class ProductRepository {

    private final JdbcTemplate jdbc;

    public ProductRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ProductView> findPage(SearchQuery query) {
        Where where = where(query);
        String sql = "SELECT id, name, category, price_cents FROM products" + where.sql
                + " ORDER BY name_key ASC, id ASC LIMIT ? OFFSET ?";
        List<Object> args = new ArrayList<>(where.args);
        args.add(query.size());
        args.add(query.offset());
        return jdbc.query(sql,
                (rs, i) -> new ProductView(rs.getString("id"), rs.getString("name"),
                        rs.getString("category"), rs.getLong("price_cents")),
                args.toArray());
    }

    public long count(SearchQuery query) {
        Where where = where(query);
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM products" + where.sql, Long.class, where.args.toArray());
        return total == null ? 0 : total;
    }

    private static Where where(SearchQuery query) {
        // active = TRUE is always part of the predicate: hidden products are never searchable.
        StringBuilder sql = new StringBuilder(" WHERE active = TRUE");
        List<Object> args = new ArrayList<>();
        if (query.category() != null) {
            sql.append(" AND category = ?");
            args.add(query.category().name());
        }
        if (!query.prefix().isEmpty()) {
            sql.append(" AND name_key LIKE ? ESCAPE '\\'");
            args.add(query.likePattern());
        }
        return new Where(sql.toString(), args);
    }

    private record Where(String sql, List<Object> args) {
    }
}
