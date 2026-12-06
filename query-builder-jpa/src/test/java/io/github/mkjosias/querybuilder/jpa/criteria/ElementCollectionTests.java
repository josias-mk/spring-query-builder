package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class ElementCollectionTests extends IntegrationTestBase {

    private List<Product> products(String... keysAndValues) {
        ParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());
    }

    private List<Integer> productIds(String... keysAndValues) {
        return products(keysAndValues).stream().map(Product::getId).toList();
    }

    private Page<Product> productPage(int size, String... keysAndValues) {
        ParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(Translator.of(query).filters(), PageRequest.of(0, size, Translator.of(query).sort()));
    }

    private Page<Supplier> supplierPage(int size, String... keysAndValues) {
        ParsedQuery<Supplier> query = read(Queries.SUPPLIERS, keysAndValues);
        return repository(Supplier.class).findAll(Translator.of(query).filters(), PageRequest.of(0, size, Translator.of(query).sort()));
    }

    @Test
    void aFilterOnTheValuesOfAListOfSimpleValues() {
        assertThat(productIds("filter[tag][some]", "fish")).containsExactly(7, 4, 5);
    }

    @Test
    void severalValuesMatchEachProductOnce() {
        assertThat(productIds("filter[tag][some]", "fish,premium")).containsExactly(7, 4, 5, 8);
    }

    @Test
    void aTextFilterOnTheValuesOfAListOfSimpleValues() {
        assertThat(productIds("filter[tag_like]", "SAL")).containsExactly(4, 6);
    }

    @Test
    void aPageFilteredOnTheValuesKeepsTheFullPageAndTheRightTotal() {
        Page<Product> page = productPage(3, "filter[tag][some]", "fish,premium");

        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getContent()).extracting(Product::getId).containsExactly(7, 4, 5);
    }

    @Test
    void theValuesAreLoadedWithTheRowsWithoutPage() {
        ParsedQuery<Supplier> query = read(Queries.SUPPLIERS, "include", "certifications");

        List<Supplier> result = repository(Supplier.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(result).extracting(Supplier::getId).containsExactly(1, 2);
        assertThat(result.get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
        assertThat(Database.statements()).isEqualTo(2);
    }

    @Test
    void aFilterOnTheValuesDoesNotRestrictTheLoadedValues() {
        ParsedQuery<Supplier> query = read(Queries.SUPPLIERS, "include", "certifications", "filter[certification][some]", "organic");

        List<Supplier> result = repository(Supplier.class).findAll(Translator.of(query).filters(), Translator.of(query).sort());

        assertThat(result).extracting(Supplier::getId).containsExactly(1);
        assertThat(result.get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
    }

    @Test
    void theValuesAreLoadedWithThePageOfAnEntityWithoutSubEntities() {
        Page<Supplier> page = supplierPage(1, "include", "certifications");

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).extracting(Supplier::getId).containsExactly(1);
        assertThat(page.getContent().get(0).getCertifications()).containsExactlyInAnyOrder("ISO9001", "organic");
        assertThat(Database.statements()).isEqualTo(3);
    }

    @Test
    void aFilterOnTheValuesOfAnEntityWithoutSubEntitiesReturnsEachRowOnce() {
        Page<Supplier> page = supplierPage(5, "filter[certification][some]", "ISO9001,organic");

        assertThat(page.getContent()).extracting(Supplier::getId).containsExactly(1, 2);
    }

    @Test
    void theValuesOfAnEntityWithSubEntitiesAreLoadedWithThePage() {
        Page<Product> page = productPage(3, "include", "tags");

        assertThat(page.getContent()).extracting(product -> product.getTags().stream().sorted().toList())
                .containsExactly(List.of("sweet"), List.of("fish", "premium"), List.of("hot", "tea"));
    }
}
