package com.example.search;

/** Public product fields only; the internal name_key and active flag are not exposed. */
public record ProductView(String id, String name, String category, long priceCents) {
}
