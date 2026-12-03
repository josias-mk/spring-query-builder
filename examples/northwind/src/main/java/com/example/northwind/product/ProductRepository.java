package com.example.northwind.product;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default JpaUrlQuery<Product> urlQuery() {
        return JpaUrlQuery.of(Product.class)
                .filterable(
                        bind("category", "category.name"),
                        bind("discontinued"),
                        bind("tag", "tags"),
                        bind("rating_over", "rating").compare(GREATER_THAN))
                .sortable(
                        bind("name"),
                        bind("unit_price"))
                .includable(bind("category"))
                .defaultSort("name")
                .build();
    }
}
