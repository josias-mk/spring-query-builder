package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class InheritanceTests extends IntegrationTestBase {

    private List<PerishableProduct> perishables(String... keysAndValues) {
        ParsedQuery<PerishableProduct> query = read(Queries.PERISHABLES, keysAndValues);
        return repository(PerishableProduct.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());
    }

    @Test
    void aQueryOnTheBaseEntityReturnsEveryKind() {
        ParsedQuery<Product> query = read(Queries.PRODUCTS);

        List<Product> products = repository(Product.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(products).hasSize(8);
        assertThat(products).filteredOn(product -> product instanceof PerishableProduct)
                .extracting(Product::getId).containsExactlyInAnyOrder(4, 5, 7);
    }

    @Test
    void aQueryOnASubEntityReturnsOnlyItsKind() {
        assertThat(perishables()).extracting(Product::getId).containsExactly(7, 4, 5);
    }

    @Test
    void aFilterOnAnInheritedPathWorksOnASubEntity() {
        assertThat(perishables("filter[category]", "Seafood")).extracting(Product::getId).containsExactly(7, 4, 5);
        assertThat(perishables("filter[category]", "Beverages")).isEmpty();
    }

    @Test
    void aFilterOnAnAttributeOfTheSubEntity() {
        assertThat(perishables("filter[shelf_over]", "4")).extracting(Product::getId).containsExactly(4, 5);
    }

    @Test
    void anInheritedSingleRelationIsLoadedWithThePageOfASubEntity() {
        ParsedQuery<PerishableProduct> query = read(Queries.PERISHABLES, "include", "category");

        Page<PerishableProduct> page = repository(PerishableProduct.class).findAll(Translator.of(query).filters(), PageRequest.of(0, 2, Translator.of(query).sort()));

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(Product::getId).containsExactly(7, 4);
        assertThat(page.getContent()).allMatch(product -> Hibernate.isInitialized(product.getCategory()));
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void anInheritedListIsLoadedWithTheRowsOfASubEntityWithoutPage() {
        List<PerishableProduct> result = perishables("include", "category,tags");

        assertThat(result).extracting(Product::getId).containsExactly(7, 4, 5);
        assertThat(result).allMatch(product -> !product.getTags().isEmpty());
        assertThat(Database.statements()).isEqualTo(2);
    }
}
