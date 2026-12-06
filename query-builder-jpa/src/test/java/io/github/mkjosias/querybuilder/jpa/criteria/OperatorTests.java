package io.github.mkjosias.querybuilder.jpa.criteria;

import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.jpa.Translator;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import io.github.mkjosias.querybuilder.jpa.Jpa;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.List;
import org.junit.jupiter.api.Test;

class OperatorTests extends IntegrationTestBase {

    private static final UrlQueryDeclaration<Order> ORDERS = UrlQuery.of(Jpa.model(Order.class))
            .filterables(
                    bind("status"),
                    bind("order_date"),
                    bind("shipped_date"),
                    bind("freight").operators(GREATER_THAN),
                    bind("country", "customer.address.country"),
                    bind("city", "customer.address.city"),
                    bind("customer", "customer.id"))
            .build();

    private List<Integer> found(String... keysAndValues) {
        ParsedQuery<Order> query = read(ORDERS, keysAndValues);
        return orders.findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream().map(Order::getId).sorted().toList();
    }

    @Test
    void equalityIsTheDefault() {
        assertThat(found("filter[status]", "SHIPPED")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
    }

    @Test
    void inTakesSeveralValues() {
        assertThat(found("filter[status][in]", "NEW,CANCELLED")).containsExactly(4, 6, 9, 12);
    }

    @Test
    void notEqual() {
        assertThat(found("filter[status][ne]", "SHIPPED")).containsExactly(4, 6, 9, 12);
    }

    @Test
    void greaterThanOnANumber() {
        assertThat(found("filter[freight][gt]", "30")).containsExactly(2, 5, 8, 10, 12);
    }

    @Test
    void atLeastOnADate() {
        assertThat(found("filter[order_date][gte]", "2026-06-01")).containsExactly(10, 11, 12);
    }

    @Test
    void betweenOnADate() {
        assertThat(found("filter[order_date][between]", "2026-02-01,2026-03-31")).containsExactly(2, 3, 4, 5);
    }

    @Test
    void nullTrueFindsTheEmptyOnes() {
        assertThat(found("filter[shipped_date][null]", "true")).containsExactly(4, 6, 9, 12);
    }

    @Test
    void nullFalseFindsTheOthers() {
        assertThat(found("filter[shipped_date][null]", "false")).containsExactly(1, 2, 3, 5, 7, 8, 10, 11);
    }

    @Test
    void aTextPathGoesThroughARelation() {
        assertThat(found("filter[country]", "France")).containsExactly(3, 4, 7, 8, 9, 12);
    }

    @Test
    void aTextOperatorOnATextPath() {
        assertThat(found("filter[city][starts]", "Ly")).containsExactly(7, 8, 9);
        assertThat(found("filter[city][contains]", "ar")).containsExactly(3, 4, 12);
        assertThat(found("filter[city][ends]", "on")).containsExactly(7, 8, 9);
    }

    @Test
    void aTextOperatorWithSeveralValuesMatchesAnyOfThem() {
        List<Integer> withAr = found("filter[city][contains]", "ar");
        List<Integer> withLy = found("filter[city][contains]", "Ly");

        List<Integer> either = found("filter[city][contains]", "ar,Ly");

        assertThat(either).containsExactlyInAnyOrderElementsOf(
                java.util.stream.Stream.concat(withAr.stream(), withLy.stream()).distinct().toList());
        assertThat(either).hasSizeGreaterThan(withAr.size()).hasSizeGreaterThan(withLy.size());
    }

    @Test
    void severalFiltersAreCombinedWithAnd() {
        assertThat(found("filter[country]", "France", "filter[status]", "NEW")).containsExactly(4, 9, 12);
    }
}
