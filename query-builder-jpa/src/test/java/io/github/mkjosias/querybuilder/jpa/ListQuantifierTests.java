package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.northwind.customer.Customer;
import com.example.northwind.order.Order;
import com.example.northwind.product.Product;
import io.github.mkjosias.querybuilder.error.UnknownParameterException;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.List;
import org.junit.jupiter.api.Test;

class ListQuantifierTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
            .filterables(
                    bind("product", "details.product.name"),
                    bind("quantity", "details.quantity"),
                    bind("status"))
            .build();

    private List<Integer> ids(String... keysAndValues) {
        ParsedQuery<Order> query = read(ORDERS, keysAndValues);
        return orderIdsOf(orders.findAll(Translator.of(query).filters(), Translator.of(query).sort()));
    }

    private static final UrlQueryDeclaration<Customer> CUSTOMERS = UrlQuery.of(Jpa.model(Customer.class))
            .filterables(bind("demographic", "demographics.id"))
            .build();

    private List<String> customerIdsOf(String... keysAndValues) {
        ParsedQuery<Customer> query = read(CUSTOMERS, keysAndValues);
        return customers.findAll(Translator.of(query).filters()).stream().map(Customer::getId).sorted().toList();
    }

    @Test
    void someKeepsTheOrdersWithAtLeastOneMatchingLine() {
        assertThat(ids("filter[product][some]", "Chai")).containsExactly(1, 4, 7, 11);
        assertThat(ids("filter[quantity][some][gt]", "20")).containsExactly(7, 8);
    }

    @Test
    void aFilterThroughAListWithoutQuantifierIsRefused() {
        assertThatThrownBy(() -> ids("filter[product]", "Chai"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: filter[product]; allowed: every, none, some");
        assertThatThrownBy(() -> ids("filter[quantity][gt]", "5"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: filter[quantity][gt]; allowed: every, none, some");
    }

    @Test
    void aParentWithoutLinesNeverHasAMatchingLine() {
        assertThat(customerIdsOf("filter[demographic][some][null]", "true")).isEmpty();
        assertThat(customerIdsOf("filter[demographic][some][ne]", "RETAIL")).containsExactly("BONAP", "ERNSH", "FRUIT");
        assertThat(customerIdsOf("filter[demographic][none][null]", "true"))
                .containsExactly("ALFKI", "BONAP", "ERNSH", "FRUIT", "HANAR");
    }

    private List<Integer> productIdsOf(String... keysAndValues) {
        ParsedQuery<Product> query = read(Queries.PRODUCTS, keysAndValues);
        return repository(Product.class).findAll(Translator.of(query).filters()).stream().map(Product::getId).sorted().toList();
    }

    @Test
    void nullIsRefusedOnAListOfValues() {
        for (String quantifier : List.of("some", "none", "every")) {
            assertThatThrownBy(() -> productIdsOf("filter[tag][" + quantifier + "][null]", "true"))
                    .isInstanceOf(UnknownParameterException.class)
                    .hasMessage("undeclared parameter: filter[tag][" + quantifier + "][null]; allowed: contains, ends, eq, exact, in, ne, starts");
        }
        assertThat(productIdsOf("filter[tag][none]", "sweet")).containsExactly(1, 2, 4, 5, 6, 7);
    }

    @Test
    void noneKeepsTheOrdersWithoutAnyMatchingLine() {
        assertThat(ids("filter[product][none]", "Chai")).containsExactly(2, 3, 5, 6, 8, 9, 10, 12);
    }

    @Test
    void noneCombinesWithAComparison() {
        assertThat(ids("filter[product][none][contains]", "Cha")).containsExactly(3, 5, 8, 10, 12);
    }

    @Test
    void everyKeepsTheOrdersWhoseLinesAllMatch() {
        assertThat(ids("filter[quantity][every][gt]", "5")).containsExactly(7, 10);
        assertThat(ids("filter[product][every]", "Chai")).isEmpty();
    }

    @Test
    void noneAndEveryJoinTheOtherFilters() {
        assertThat(ids("filter[product][none]", "Chai", "filter[status]", "SHIPPED"))
                .isSubsetOf(2, 3, 5, 6, 8, 9, 10, 12)
                .doesNotContain(1, 4, 7, 11);
    }

    @Test
    void aQuantifierOnAFieldOutsideAListIsRefused() {
        assertThatThrownBy(() -> ids("filter[status][none]", "NEW"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: filter[status][none]; allowed: none");
    }

    @Test
    void anUnknownQuantifierIsRefused() {
        assertThatThrownBy(() -> ids("filter[product][all][eq]", "Chai"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessageStartingWith("undeclared parameter: filter[product][all][eq]");
        assertThatThrownBy(() -> ids("filter[product][all]", "Chai"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessageStartingWith("undeclared parameter: filter[product][all]");
    }
}
