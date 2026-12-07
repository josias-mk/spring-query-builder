package com.example.northwind.product;

import io.github.josiasmk.querybuilder.jpa.Query;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
class ProductService {

    private final ProductRepository products;

    ProductService(ProductRepository products) {
        this.products = products;
    }

    Page<ProductResponse> search(Query<Product> query, Pageable pageable) {
        return products.findAll(query.specification(), PageRequest.of(pageable.getPageNumber(), pageable.getPageSize())).map(ProductResponse::from);
    }

    Optional<ProductResponse> find(int id, Query<Product> query) {
        Specification<Product> thisOne = (product, criteria, cb) -> cb.equal(product.get("id"), id);
        return products.findOne(query.specification().and(thisOne)).map(ProductResponse::from);
    }
}
