package com.example.northwind.product;

import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ProductController {

    private final ProductRepository products;

    ProductController(ProductRepository products) {
        this.products = products;
    }

    @GetMapping("/products")
    Page<ProductResponse> index(JpaParsedQuery<Product> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), query.sort());
        return products.findAll(query.where(), pageRequest).map(ProductResponse::from);
    }

    @GetMapping("/products/{id}")
    ResponseEntity<ProductResponse> show(@PathVariable int id, JpaParsedQuery<Product> query) {
        Specification<Product> thisOne = (product, criteria, cb) -> cb.equal(product.get("id"), id);
        return products.findOne(query.where().and(thisOne))
                .map(ProductResponse::from)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
