package com.example.northwind.product;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.AbstractApiIntegrationTests;
import com.jayway.jsonpath.DocumentContext;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductControllerIntegrationTests extends AbstractApiIntegrationTests {

    private List<Integer> ids(DocumentContext json) {
        return column(json, "id");
    }

    @Test
    void productsAreSortedByNameByDefault() throws Exception {
        assertThat(ids(answer(200, "/products"))).containsExactly(3, 7, 1, 2, 4, 5, 8, 6);
    }

    @Test
    void aFilterCanGoThroughTheCategory() throws Exception {
        assertThat(ids(answer(200, "/products", "filter[category]", "Seafood"))).containsExactly(7, 4, 5);
    }

    @Test
    void aBooleanFilterIsRead() throws Exception {
        assertThat(ids(answer(200, "/products", "filter[discontinued]", "true"))).containsExactly(6);
    }

    @Test
    void aFilterCanGoThroughAListOfValues() throws Exception {
        assertThat(ids(answer(200, "/products", "filter[tag][some]", "fish"))).containsExactly(7, 4, 5);
    }

    @Test
    void aComparisonFilterReadsANumber() throws Exception {
        assertThat(ids(answer(200, "/products", "filter[rating_over]", "4.5"))).containsExactly(7, 4);
    }

    @Test
    void theMostExpensiveProductsFirst() throws Exception {
        assertThat(ids(answer(200, "/products", "sort", "-unit_price", "paginate", "3"))).containsExactly(8, 7, 4);
    }

    @Test
    void theCategoryOfEachProductOfThePageIsLoadedOnRequest() throws Exception {
        DocumentContext json = answer(200, "/products", "filter[tag][some]", "fish", "include", "category");

        List<String> categories = json.read("$.content[*].category");
        assertThat(categories).containsExactly("Seafood", "Seafood", "Seafood");
        assertThat(number(json, "totalElements")).isEqualTo(3);
    }

    @Test
    void oneProductWithItsCategory() throws Exception {
        DocumentContext json = answer(200, "/products/1", "include", "category");

        assertThat(json.read("$.name", String.class)).isEqualTo("Chai");
        assertThat(json.read("$.category", String.class)).isEqualTo("Beverages");
    }

    @Test
    void aMissingProductIs404() throws Exception {
        answer(404, "/products/99");
    }
}
