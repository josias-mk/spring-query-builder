package com.example.northwind.product;

import java.math.BigDecimal;
import org.hibernate.Hibernate;

record ProductResponse(
        Integer id, String name, BigDecimal unitPrice, boolean discontinued, Double rating, String category) {

    static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getUnitPrice(),
                product.isDiscontinued(),
                product.getRating(),
                product.getCategory() != null && Hibernate.isInitialized(product.getCategory())
                        ? product.getCategory().getName()
                        : null);
    }
}
