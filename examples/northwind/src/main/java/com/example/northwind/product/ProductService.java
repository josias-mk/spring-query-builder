package com.example.northwind.product;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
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

    Page<ProductResponse> search(ParsedQuery<Product> query, Pageable pageable) {
        PageRequest pageRequest = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Translator.of(query).sort());
        return products.findAll(Translator.of(query).filters(), pageRequest).map(product -> ProductResponse.from(product, query));
    }

    Optional<ProductResponse> find(int id, ParsedQuery<Product> query) {
        Specification<Product> thisOne = (product, criteria, cb) -> cb.equal(product.get("id"), id);
        return products.findOne(Translator.of(query).filters().and(thisOne)).map(product -> ProductResponse.from(product, query));
    }
}
