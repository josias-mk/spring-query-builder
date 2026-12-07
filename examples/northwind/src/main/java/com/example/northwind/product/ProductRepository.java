package com.example.northwind.product;

import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;

import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Query;
import io.github.josiasmk.querybuilder.jpa.Jpa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

interface ProductRepository extends JpaRepository<Product, Integer>, JpaSpecificationExecutor<Product> {

    default QueryDeclaration<Product, Query<Product>> declaration() {
        return QueryDeclaration.of(Jpa.model(Product.class))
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
