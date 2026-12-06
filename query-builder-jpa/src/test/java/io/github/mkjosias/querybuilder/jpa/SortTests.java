package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.UrlQueryDeclaration;
import static io.github.mkjosias.querybuilder.UrlQuery.bind;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.mkjosias.querybuilder.jpa.utils.Queries;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class SortTests extends IntegrationTestBase {

    @Test
    void theDefaultSortApplies() {
        assertThat(orderIds()).containsExactly(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
    }

    @Test
    void anAscendingSortOnAValue() {
        assertThat(orderIds("filter[freight_min]", "0", "sort", "freight")).containsExactly(11, 4, 3, 9, 7, 1, 10, 8, 2, 12, 5);
    }

    @Test
    void aDescendingSortOnAValue() {
        assertThat(orderIds("filter[freight_min]", "0", "sort", "-freight")).containsExactly(5, 12, 2, 8, 10, 1, 7, 9, 3, 4, 11);
    }

    @Test
    void aRowWithoutAValueComesLastWhateverTheDirection() {
        assertThat(orderIds("sort", "freight")).containsExactly(11, 4, 3, 9, 7, 1, 10, 8, 2, 12, 5, 6);
        assertThat(orderIds("sort", "-freight")).containsExactly(5, 12, 2, 8, 10, 1, 7, 9, 3, 4, 11, 6);
    }

    @Test
    void aRowWithoutAValueComesLastInAPageToo() {
        assertThat(orderIdsOf(orderPage(2, 5, "sort", "freight").getContent())).containsExactly(5, 6);
        assertThat(orderIdsOf(orderPage(2, 5, "sort", "-freight").getContent())).containsExactly(11, 6);
    }

    @Test
    void severalKeysKeepTheRequestedOrderOfKeys() {
        assertThat(orderIds("sort", "company,order_date")).containsExactly(7, 8, 9, 1, 2, 11, 3, 4, 12, 5, 6, 10);
    }

    @Test
    void rowsWithTheSameValueComeInTheOrderOfTheirPrimaryKey() {
        assertThat(orderIds("sort", "company")).containsExactly(7, 8, 9, 1, 2, 11, 3, 4, 12, 5, 6, 10);
        assertThat(orderIds("sort", "-company")).containsExactly(10, 5, 6, 3, 4, 12, 1, 2, 11, 7, 8, 9);
    }

    @Test
    void everyRowComesOnExactlyOnePageWhenTheSortedValueRepeats() {
        List<Integer> seen = new ArrayList<>();
        for (int page = 0; page < 6; page++) {
            seen.addAll(orderIdsOf(orderPage(page, 2, "sort", "company").getContent()));
        }

        assertThat(seen).containsExactly(7, 8, 9, 1, 2, 11, 3, 4, 12, 5, 6, 10);
    }

    @Test
    void thePrimaryKeyIsNotAddedTwice() {
        UrlQueryDeclaration<Order> byNumber = UrlQuery.of(Jpa.model(Order.class)).sortables(bind("number", "id"), bind("freight")).build();

        assertThat(Translator.of(read(byNumber, "sort", "-number")).sort()).isEqualTo(Sort.by(Sort.Order.desc("id").nullsLast()));
        assertThat(Translator.of(read(byNumber, "sort", "freight")).sort())
                .isEqualTo(Sort.by(Sort.Order.asc("freight").nullsLast(), Sort.Order.asc("id")));
        assertThat(Translator.of(read(byNumber)).sort()).isEqualTo(Sort.by(Sort.Order.asc("id")));
    }

    @Test
    void aCompositeKeyAddsEachOfItsAttributes() {
        UrlQueryDeclaration<OrderDetail> details = UrlQuery.of(Jpa.model(OrderDetail.class)).sortables(bind("quantity")).build();

        assertThat(Translator.of(read(details, "sort", "quantity")).sort())
                .isEqualTo(Sort.by(Sort.Order.asc("quantity").nullsLast(), Sort.Order.asc("id")));
        assertThat(repository(OrderDetail.class).findAll(Translator.of(read(details, "sort", "quantity")).filters(), Translator.of(read(details, "sort", "quantity")).sort()))
                .hasSize(24);
    }

    @Test
    void aFilterAndASortAreAppliedTogether() {
        assertThat(orderIds("filter[customer]", "FRUIT", "sort", "-order_date")).containsExactly(9, 8, 7);
    }

    @Test
    void theDefaultSortOfAnotherDeclaration() {
        var query = read(Queries.EMPLOYEES);

        assertThat(repository(Employee.class).findAll(Translator.of(query).filters(), Translator.of(query).sort()).stream().map(Employee::getId))
                .containsExactly(2, 5, 1, 4, 3);
    }
}
