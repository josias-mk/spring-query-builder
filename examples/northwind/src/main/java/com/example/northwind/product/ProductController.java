package com.example.northwind.product;

import io.github.mkjosias.querybuilder.ParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @GetMapping("/products")
    Page<ProductResponse> index(ParsedQuery<Product> query, Pageable pageable) {
        return products.search(query, pageable);
    }

    @GetMapping("/products/{id}")
    ResponseEntity<ProductResponse> show(@PathVariable int id, ParsedQuery<Product> query) {
        return products.find(id, query).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
