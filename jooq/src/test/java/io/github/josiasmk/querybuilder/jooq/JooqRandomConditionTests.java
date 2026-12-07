package io.github.josiasmk.querybuilder.jooq;

import static io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.ITERATIONS;
import static io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.SEED;
import static org.assertj.core.api.Assertions.assertThat;

import com.example.northwind.order.Order;
import io.github.josiasmk.querybuilder.condition.And;
import io.github.josiasmk.querybuilder.condition.Comparison;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.condition.Or;
import io.github.josiasmk.querybuilder.jpa.utils.Database;
import io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions;
import io.github.josiasmk.querybuilder.scenarios.RandomOrderConditions.Node;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Random;
import org.jooq.Table;
import org.junit.jupiter.api.Test;

class JooqRandomConditionTests extends JooqTestBase {

    private static Condition<Object> physical(Condition<?> condition) {
        if (condition instanceof Comparison<?> comparison) {
            return new Comparison<>(JooqBackend.path("orders", comparison.path()), comparison.operator(), comparison.values());
        }
        if (condition instanceof And<?> and) {
            return new And<>(physical(and.left()), physical(and.right()));
        }
        if (condition instanceof Or<?> or) {
            return new Or<>(physical(or.left()), physical(or.right()));
        }
        throw new IllegalStateException("unexpected condition " + condition);
    }

    @Test
    void theDatabaseAndAnInMemoryEvaluationAgreeOnRandomConditionTrees() {
        EntityManager entityManager = Database.entityManager();
        try {
            List<Order> everything = entityManager.createQuery("from Order", Order.class).getResultList();
            assertThat(everything).hasSize(12);
            Table<?> orders = table("orders");
            JooqPathModel model = new JooqPathModel(orders, orders.getSchema().getTables());
            Random random = new Random(SEED);

            for (int i = 0; i < ITERATIONS; i++) {
                Node node = RandomOrderConditions.build(random, 3);
                org.jooq.Condition where = new JooqTranslator(new JooqSql(model), orders).conjunction(physical(node.condition()));

                List<Integer> fromDatabase = DSL_CONTEXT.select(orders.field("id")).from(orders).where(where)
                        .fetch(0, Integer.class);
                List<Integer> inMemory = everything.stream().filter(node.memory()).map(Order::getId).toList();

                assertThat(fromDatabase)
                        .as("seed %d, iteration %d, condition %s", SEED, i, node.condition())
                        .containsExactlyInAnyOrderElementsOf(inMemory);
            }
        } finally {
            entityManager.close();
        }
    }
}
