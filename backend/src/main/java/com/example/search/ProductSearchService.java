package com.example.search;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductSearchService {

    private final ProductRepository repository;

    public ProductSearchService(ProductRepository repository) {
        this.repository = repository;
    }

    public SearchResponse search(SearchQuery query) {
        long total = repository.count(query);
        // An out-of-range (but valid) page still reports the real total, just with no items.
        List<ProductView> items = query.offset() >= total ? List.of() : repository.findPage(query);
        return SearchResponse.of(items, query, total);
    }
}
