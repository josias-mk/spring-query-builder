package io.github.josiasmk.querybuilder.jpa.criteria;

import static io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.ITERATIONS;
import static io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.SEED;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.jpa.utils.IntegrationTestBase;
import io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions;
import io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.Node;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

class RandomConditionTests extends IntegrationTestBase {

    @Test
    void theDatabaseAndAnInMemoryEvaluationAgreeOnRandomConditionTrees() {
        List<Order> everything = orders.findAll();
        assertThat(everything).hasSize(12);
        Random random = new Random(SEED);

        for (int i = 0; i < ITERATIONS; i++) {
            Node node = RandomOrderConditions.build(random, 3);
            Specification<Order> specification = node.condition().accept(CriteriaTranslator.<Order>standard());

            List<Integer> fromDatabase = orderIdsOf(orders.findAll(specification));
            List<Integer> inMemory = orderIdsOf(everything.stream().filter(node.memory()).toList());

            assertThat(fromDatabase)
                    .as("seed %d, iteration %d, condition %s", SEED, i, node.condition())
                    .containsExactlyInAnyOrderElementsOf(inMemory);
        }
    }

    @Test
    void theTreesCoverBothEmptyAndNonEmptyResults() {
        List<Order> everything = orders.findAll();
        Random random = new Random(SEED);
        int empty = 0;
        int full = 0;

        for (int i = 0; i < ITERATIONS; i++) {
            long matches = everything.stream().filter(RandomOrderConditions.build(random, 3).memory()).count();
            if (matches == 0) {
                empty++;
            } else if (matches == everything.size()) {
                full++;
            }
        }

        assertThat(empty).isPositive();
        assertThat(ITERATIONS - empty - full).isGreaterThan(ITERATIONS / 4);
    }
}
