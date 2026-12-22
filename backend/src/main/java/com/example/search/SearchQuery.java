package com.example.search;

import java.util.Locale;

/**
 * Validated, normalized search parameters. All parsing lives here (pure logic, no Spring)
 * so the rules from the spec can be unit-tested directly.
 *
 * @param prefix   trimmed, lower-cased (Locale.ROOT) name prefix; empty matches everything
 * @param category exact category, or null for all categories
 */
public record SearchQuery(String prefix, Category category, int page, int size) {

    public static final int MAX_QUERY_LENGTH = 80;
    public static final int MAX_PAGE = 1000;
    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 100;
    public static final int DEFAULT_SIZE = 20;

    /** Parses raw request parameters (any of which may be null) into a query, or throws InvalidSearchException. */
    public static SearchQuery parse(String q, String category, String page, String size) {
        String prefix = q == null ? "" : q.trim();
        if (prefix.length() > MAX_QUERY_LENGTH) {
            throw new InvalidSearchException("q must be at most " + MAX_QUERY_LENGTH + " characters");
        }
        prefix = prefix.toLowerCase(Locale.ROOT);

        return new SearchQuery(
                prefix,
                parseCategory(category),
                parseInt("page", page, 0, 0, MAX_PAGE),
                parseInt("size", size, DEFAULT_SIZE, MIN_SIZE, MAX_SIZE));
    }

    private static Category parseCategory(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        for (Category c : Category.values()) {
            if (c.name().equals(value)) { // case-sensitive on purpose
                return c;
            }
        }
        throw new InvalidSearchException("category must be one of TOOLS, OFFICE, ELECTRONICS");
    }

    private static int parseInt(String name, String raw, int defaultValue, int min, int max) {
        if (raw == null || raw.isBlank()) {
            return defaultValue;
        }
        int value;
        try {
            value = Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new InvalidSearchException(name + " must be an integer");
        }
        if (value < min || value > max) {
            throw new InvalidSearchException(name + " must be between " + min + " and " + max);
        }
        return value;
    }

    /**
     * Turns the user's prefix into a SQL LIKE pattern where every character is literal:
     * the LIKE wildcards (% and _) and the escape character itself are escaped, then a single
     * trailing % makes it a prefix match. User input is never interpreted as a pattern or regex.
     */
    public String likePattern() {
        StringBuilder sb = new StringBuilder(prefix.length() + 1);
        for (char ch : prefix.toCharArray()) {
            if (ch == '\\' || ch == '%' || ch == '_') {
                sb.append('\\');
            }
            sb.append(ch);
        }
        return sb.append('%').toString();
    }

    public long offset() {
        return (long) page * size;
    }
}
