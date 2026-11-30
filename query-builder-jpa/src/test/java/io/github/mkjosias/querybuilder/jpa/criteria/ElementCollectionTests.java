package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.mkjosias.querybuilder.jpa.JpaParsedQuery;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.hibernate.Hibernate;
import org.hibernate.exception.SQLGrammarException;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class ElementCollectionTests extends IntegrationTestBase {

    private List<Product> products(String... keysAndValues) {
        JpaParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(query.where(), query.sort());
    }

    private List<Integer> productIds(String... keysAndValues) {
        return products(keysAndValues).stream().map(Product::getId).toList();
    }

    private Page<Product> productPage(int size, String... keysAndValues) {
        JpaParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(query.where(), PageRequest.of(0, size, query.sort()));
    }

    private Page<Supplier> supplierPage(int size, String... keysAndValues) {
        JpaParsedQuery<Supplier> query = read(Queries.SUPPLIERS, keysAndValues);
        return repository(Supplier.class).findAll(query.where(), PageRequest.of(0, size, query.sort()));
    }

    @Test
    void aFilterOnTheValuesOfAListOfSimpleValues() {
        assertThat(productIds("filter[tag]", "fish")).containsExactly(7, 4, 5);
    }

    @Test
    void severalValuesMatchEachProductOnce() {
        assertThat(productIds("filter[tag]", "fish,premium")).containsExactly(7, 4, 5, 8);
    }

    @Test
    void aTextFilterOnTheValuesOfAListOfSimpleValues() {
        assertThat(productIds("filter[tag_like]", "SAL")).containsExactly(4, 6);
    }

    @Test
    void aPageFilteredOnTheValuesKeepsTheFullPageAndTheRightTotal() {
        Page<Product> page = productPage(3, "filter[tag]", "fish,premium");

        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getContent()).extracting(Product::getId).containsExactly(7, 4, 5);
    }

    @Test
    void theValuesAreLoadedWithTheRowsWithoutPage() {
        JpaParsedQuery<Supplier> query = read(Queries.SUPPLIERS, "include", "certifications");

        List<Supplier> result = repository(Supplier.class).findAll(query.where(), query.sort());

        assertThat(result).extracting(Supplier::getId).containsExactly(1, 2);
        assertThat(result).allMatch(supplier -> Hibernate.isInitialized(supplier.getCertifications()));
        assertThat(result.get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void aFilterOnTheValuesDoesNotRestrictTheLoadedValues() {
        JpaParsedQuery<Supplier> query = read(Queries.SUPPLIERS, "include", "certifications", "filter[certification]", "organic");

        List<Supplier> result = repository(Supplier.class).findAll(query.where(), query.sort());

        assertThat(result).extracting(Supplier::getId).containsExactly(1);
        assertThat(result.get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
    }

    @Test
    void theValuesAreLoadedWithThePageOfAnEntityWithoutSubEntities() {
        Page<Supplier> page = supplierPage(1, "include", "certifications");

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Supplier::getId).containsExactly(1);
        assertThat(Hibernate.isInitialized(page.getContent().get(0).getCertifications())).isTrue();
        assertThat(page.getContent().get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void aFilterOnTheValuesOfAnEntityWithoutSubEntitiesReturnsEachRowOnce() {
        Page<Supplier> page = supplierPage(5, "filter[certification]", "ISO9001,organic");

        assertThat(page.getContent()).extracting(Supplier::getId).containsExactly(1, 2);
    }

    @Test
    void hibernateCannotFetchAListOfAnEntityThatHasSubEntitiesWithTheirOwnColumns() {
        assertThatThrownBy(() -> productPage(3, "include", "tags")).isInstanceOf(SQLGrammarException.class);
        assertThatThrownBy(() -> products("include", "tags")).isInstanceOf(SQLGrammarException.class);
    }
}
