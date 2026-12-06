package io.github.mkjosias.querybuilder.jpa.criteria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.product.Product;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.junit.jupiter.api.Test;

class ValueTypeTests extends IntegrationTestBase {

    private List<Integer> productIds(String... keysAndValues) {
        ParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream().map(Product::getId).sorted().toList();
    }

    @Test
    void anEnumIsReadFromItsName() {
        assertThat(orderIds("filter[status]", "SHIPPED")).containsExactlyInAnyOrder(1, 2, 3, 5, 7, 8, 10, 11);
        assertThat(orderIds("filter[status]", "NEW,CANCELLED")).containsExactlyInAnyOrder(4, 6, 9, 12);
    }

    @Test
    void anUnknownEnumNameIsRefusedWith422() {
        assertThatThrownBy(() -> order("filter[status]", "LOST"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.parameter()).isEqualTo("filter.status"));
    }

    @Test
    void aUuidIsReadFromItsText() {
        assertThat(orderIds("filter[tracking]", "a0000000-0000-0000-0000-000000000005")).containsExactly(5);
        assertThat(orderIds("filter[tracking]", "a0000000-0000-0000-0000-000000000003,a0000000-0000-0000-0000-000000000008"))
                .containsExactlyInAnyOrder(3, 8);
    }

    @Test
    void anUnreadableUuidIsRefusedWith422() {
        assertThatThrownBy(() -> order("filter[tracking]", "123"))
                .isInstanceOfSatisfying(InvalidFilterValueException.class, e -> assertThat(e.parameter()).isEqualTo("filter.tracking"));
    }

    @Test
    void aDateTimeWithoutZoneIsReadAndCompared() {
        assertThat(orderIds("filter[confirmed_from]", "2026-05-01T00:00:00")).containsExactlyInAnyOrder(8, 10, 11, 12);
        assertThat(orderIds("filter[confirmed_to]", "2026-02-28T23:59:59")).containsExactlyInAnyOrder(1, 2, 3);
        assertThat(orderIds("filter[confirmed_from]", "2026-02-01T00:00:00", "filter[confirmed_to]", "2026-04-30T23:59:59"))
                .containsExactlyInAnyOrder(2, 3, 5, 7);
    }

    @Test
    void aDoubleIsCompared() {
        assertThat(productIds("filter[rating_over]", "4.5")).containsExactly(4, 7);
        assertThat(productIds("filter[rating_min]", "4.5")).containsExactly(1, 4, 7);
    }

    @Test
    void aShortIsComparedAndMatched() {
        assertThat(productIds("filter[reorder_level]", "0")).containsExactly(6);
        assertThat(productIds("filter[reorder_over]", "10")).containsExactly(2, 4, 5, 8);
    }

    @Test
    void aBooleanIsMatched() {
        assertThat(productIds("filter[discontinued]", "true")).containsExactly(6);
        assertThat(productIds("filter[discontinued]", "false")).containsExactly(1, 2, 3, 4, 5, 7, 8);
    }
}
