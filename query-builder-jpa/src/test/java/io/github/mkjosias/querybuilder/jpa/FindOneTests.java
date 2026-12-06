package io.github.mkjosias.querybuilder.jpa;
import io.github.mkjosias.querybuilder.ParsedQuery;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import io.github.mkjosias.querybuilder.jpa.utils.Database;
import io.github.mkjosias.querybuilder.jpa.utils.IntegrationTestBase;
import java.util.Optional;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

class FindOneTests extends IntegrationTestBase {

    private static Specification<Order> row(int id) {
        return (root, criteria, cb) -> cb.equal(root.get("id"), id);
    }

    @Test
    void findOneReturnsTheRowWithItsRequestedRelations() {
        ParsedQuery<Order> query = order("include", "customer,employee");

        Optional<Order> found = orders.findOne(Translator.of(query).filters().and(row(5)));

        assertThat(found).isPresent();
        assertThat(Hibernate.isInitialized(found.get().getCustomer())).isTrue();
        assertThat(found.get().getCustomer().getId()).isEqualTo("ERNSH");
        assertThat(found.get().getEmployee().getLastName()).isEqualTo("King");
        assertThat(Database.statements()).isEqualTo(1);
    }

    @Test
    void findOneWithoutAMatchIsEmpty() {
        ParsedQuery<Order> query = order("include", "customer");

        assertThat(orders.findOne(Translator.of(query).filters().and(row(99)))).isEmpty();
    }

    @Test
    void aRowWithoutTheRelationIsStillFound() {
        ParsedQuery<Order> query = order("include", "employee,shipper");

        Order found = orders.findOne(Translator.of(query).filters().and(row(6))).orElseThrow();

        assertThat(found.getEmployee()).isNull();
        assertThat(found.getShipper()).isNull();
    }

    @Test
    void findOneLoadsTheListOfTheRowWithOneMoreQuery() {
        ParsedQuery<Order> query = order("include", "details");

        Order found = orders.findOne(Translator.of(query).filters().and(row(2))).orElseThrow();

        assertThat(found.getDetails()).extracting(OrderDetail::getQuantity).containsExactlyInAnyOrder(10, 20, 1);
        assertThat(Database.statements()).isEqualTo(2);
    }
}
