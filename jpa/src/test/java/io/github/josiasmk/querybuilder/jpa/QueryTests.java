package io.github.josiasmk.querybuilder.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

class QueryTests extends IntegrationTestBase {

    @Test
    void aDeclarationWrittenWithJpaReadsAJpaQuery() {
        assertThat(order()).isInstanceOf(Query.class);
    }

    @Test
    void theSpecificationAloneKeepsTheSortOfTheUrl() {
        BaseQuery<Order> query = order("sort", "-freight");
        List<Integer> expected = orderIdsOf(orders.findAll(
                        Translator.of(query).filters(), PageRequest.of(0, 12, Translator.of(query).sort()))
                .getContent());

        Page<Order> page = orders.findAll(((Query<Order>) query).specification(), PageRequest.of(0, 12));

        assertThat(orderIdsOf(page.getContent())).containsExactlyElementsOf(expected);
        assertThat(page.getTotalElements()).isEqualTo(12);
    }

    @Test
    void applyOnPutsTheWhereAndTheOrderOnACriteriaQuery() {
        Query<Order> query = (Query<Order>) order("filter[status]", "NEW", "sort", "-freight");
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Order> criteria = cb.createQuery(Order.class);
        Root<Order> root = criteria.from(Order.class);

        List<Order> found = entityManager.createQuery(query.applyOn(criteria, root, cb).select(root)).getResultList();

        assertThat(orderIdsOf(found)).containsExactlyElementsOf(orderIds("filter[status]", "NEW", "sort", "-freight"));
    }
}
