package com.example.northwind.product;

import io.github.mkjosias.querybuilder.ParsedQuery;
import java.math.BigDecimal;

record ProductResponse(
        Integer id, String name, BigDecimal unitPrice, boolean discontinued, Double rating, String category) {

    static ProductResponse from(Product product, ParsedQuery<Product> query) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getUnitPrice(),
                product.isDiscontinued(),
                product.getRating(),
                query.includes("category") && product.getCategory() != null
                        ? product.getCategory().getName()
                        : null);
    }
}
