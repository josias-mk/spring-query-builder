package com.example.northwind.product;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;

import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default UrlQueryDeclaration<Product> urlQuery() {
        return UrlQuery.of(Jpa.model(Product.class))
                .filterables(
                        bind("category", "category.name"),
                        bind("discontinued"),
                        bind("tag", "tags"),
                        bind("rating_over", "rating").compare(GREATER_THAN))
                .sortables(
                        bind("name"),
                        bind("unit_price"))
                .includables(bind("category"))
                .defaultSort("name")
                .build();
    }
}
