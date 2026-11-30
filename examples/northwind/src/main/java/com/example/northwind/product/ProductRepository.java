package com.example.northwind.product;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;

import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default JpaUrlQuery<Product> urlQuery() {
        return JpaUrlQuery.of(Product.class)
                .filterable(
                        property("category", "category.name"),
                        property("discontinued"),
                        property("tag", "tags"),
                        property("rating_over", "rating").compare(GREATER_THAN))
                .sortable(
                        property("name"),
                        property("unit_price"))
                .includable(property("category"))
                .defaultSort("name")
                .build();
    }
}
