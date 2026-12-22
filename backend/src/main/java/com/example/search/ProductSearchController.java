package com.example.search;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductSearchController {

    private final ProductSearchService service;

    public ProductSearchController(ProductSearchService service) {
        this.service = service;
    }

    /**
     * Parameters are taken as strings and validated in SearchQuery, so every bad input
     * (non-numeric, out of range, unknown category, too long) gets the same 400 response.
     */
    @GetMapping("/search")
    public SearchResponse search(@RequestParam(required = false) String q,
                                 @RequestParam(required = false) String category,
                                 @RequestParam(required = false) String page,
                                 @RequestParam(required = false) String size) {
        return service.search(SearchQuery.parse(q, category, page, size));
    }
}
