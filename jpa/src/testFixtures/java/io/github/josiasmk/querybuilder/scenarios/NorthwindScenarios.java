package io.github.josiasmk.querybuilder.scenarios;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.josiasmk.querybuilder.condition.Operator;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.error.UnknownParameterException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public abstract class NorthwindScenarios {

    protected abstract Backend backend();

    private Backend.DeclaredQuery orders() {
        return backend().query("orders")
                .filter("status", "status")
                .filter("customer", "customer.id")
                .filter("country", "customer.address.country")
                .filter("employee", "employee.lastName")
                .filter("manager", "employee.manager.lastName")
                .filter("senior", "employee.manager.manager.lastName")
                .filter("shipper", "shipper.companyName")
                .filter("freight", "freight")
                .filter("order_date", "orderDate")
                .filter("shipped_date", "shippedDate")
                .filter("product", "details.product.name")
                .filter("category", "details.product.category.name")
                .filter("quantity", "details.quantity")
                .filterCompare("company", "customer.companyName", Operator.CONTAINS)
                .anyMatchContains("search", "customer.companyName", "employee.lastName")
                .sort("order_date", "orderDate")
                .sort("freight", "freight")
                .sort("company", "customer.companyName")
                .include("details", "details")
                .include("customer", "customer")
                .count("details_count", "details")
                .sum("quantity_total", "details.quantity")
                .max("highest_price", "details.unitPrice")
                .exists("has_details", "details")
                .field("id", "id")
                .field("freight", "freight")
                .relationFields("customer", "company_name", "companyName")
                .defaultSort("-order_date");
    }

    private static Map<Object, Object> byOrder(Object... values) {
        Map<Object, Object> map = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            map.put(i + 1, values[i] == null ? null : Backend.normalize(values[i]));
        }
        return map;
    }

    @Test
    void theDefaultSortApplies() {
        assertThat(orders().run().ids()).containsExactly(12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1);
    }

    @Test
    void aFieldIsComparedWithEveryOperator() {
        assertThat(orders().run("filter[status]", "NEW").ids()).containsExactlyInAnyOrder(4, 9, 12);
        assertThat(orders().run("filter[status][in]", "NEW,CANCELLED").ids()).containsExactlyInAnyOrder(4, 6, 9, 12);
        assertThat(orders().run("filter[freight][gt]", "30").ids()).containsExactlyInAnyOrder(2, 5, 8, 10, 12);
        assertThat(orders().run("filter[freight][lte]", "12.5").ids()).containsExactlyInAnyOrder(3, 4, 11);
        assertThat(orders().run("filter[order_date][between]", "2026-02-01,2026-03-31").ids()).containsExactlyInAnyOrder(2, 3, 4, 5);
        assertThat(orders().run("filter[shipped_date][null]", "true").ids()).containsExactlyInAnyOrder(4, 6, 9, 12);
        assertThat(orders().run("filter[shipped_date][ne]", "2026-02-22").ids())
                .containsExactlyInAnyOrder(1, 2, 4, 5, 6, 7, 8, 9, 10, 11, 12);
        assertThat(orders().run("filter[company]", "fruit").ids()).containsExactlyInAnyOrder(7, 8, 9);
        assertThat(orders().run("filter[search]", "ha").ids()).containsExactlyInAnyOrder(5, 6, 8, 10, 11);
    }

    @Test
    void aFilterGoesThroughRelationsToOneRow() {
        assertThat(orders().run("filter[country]", "France").ids()).containsExactlyInAnyOrder(3, 4, 7, 8, 9, 12);
        assertThat(orders().run("filter[country]", "Germany").ids()).containsExactlyInAnyOrder(1, 2, 11);
        assertThat(orders().run("filter[employee]", "Suyama").ids()).containsExactlyInAnyOrder(1, 3, 12);
        assertThat(orders().run("filter[manager]", "Fuller").ids()).containsExactlyInAnyOrder(4, 7, 8, 10, 11);
        assertThat(orders().run("filter[senior]", "Fuller").ids()).containsExactlyInAnyOrder(1, 2, 3, 5, 9, 12);
        assertThat(orders().run("filter[shipper]", "United Package").ids()).containsExactlyInAnyOrder(2, 4, 7, 9, 11);
        assertThat(orders().run("filter[customer]", "FRUIT", "sort", "-order_date").ids()).containsExactly(9, 8, 7);
    }

    @Test
    void aFilterThroughAListSaysHowManyLines() {
        assertThat(orders().run("filter[product][some]", "Chai").ids()).containsExactlyInAnyOrder(1, 4, 7, 11);
        assertThat(orders().run("filter[category][some]", "Seafood").ids()).containsExactlyInAnyOrder(1, 2, 5, 8, 9, 12);
        assertThat(orders().run("filter[product][none]", "Chai").ids()).containsExactlyInAnyOrder(2, 3, 5, 6, 8, 9, 10, 12);
        assertThat(orders().run("filter[quantity][every][gt]", "5").ids()).containsExactlyInAnyOrder(7, 10);
        assertThat(orders().run("filter[product][none][contains]", "Cha").ids()).containsExactlyInAnyOrder(3, 5, 8, 10, 12);
        assertThat(orders().run("filter[quantity][some][gt]", "20").ids()).containsExactlyInAnyOrder(7, 8);
    }

    @Test
    void severalFiltersThroughTheSameListAreTrueOnTheSameLine() {
        assertThat(orders().run("filter[product][some]", "Chai", "filter[category][some]", "Seafood").ids()).isEmpty();
        assertThat(orders().run("filter[quantity][some][gt]", "5", "filter[quantity][some][lt]", "10").ids())
                .containsExactlyInAnyOrder(4, 5, 7);
    }

    @Test
    void aSortGoesThroughARelationKeepsEmptyValuesLastAndEndsOnTheKey() {
        assertThat(orders().run("sort", "freight").ids()).containsExactly(11, 4, 3, 9, 7, 1, 10, 8, 2, 12, 5, 6);
        assertThat(orders().run("sort", "-freight").ids()).containsExactly(5, 12, 2, 8, 10, 1, 7, 9, 3, 4, 11, 6);
        assertThat(orders().run("sort", "company").ids()).containsExactly(7, 8, 9, 1, 2, 11, 3, 4, 12, 5, 6, 10);
        assertThat(orders().run("sort", "-company").ids()).containsExactly(10, 5, 6, 3, 4, 12, 1, 2, 11, 7, 8, 9);
        assertThat(orders().run("sort", "-company,-order_date").ids()).containsExactly(10, 6, 5, 12, 4, 3, 11, 2, 1, 9, 8, 7);
    }

    @Test
    void aPageFollowsTheSort() {
        assertThat(orders().page(0, 5, "sort", "freight").ids()).containsExactly(11, 4, 3, 9, 7);
        assertThat(orders().page(1, 5, "sort", "freight").ids()).containsExactly(1, 10, 8, 2, 12);
        assertThat(orders().page(2, 5, "sort", "freight").ids()).containsExactly(5, 6);
    }

    @Test
    void anIncludedListHoldsEveryLineEvenWithAFilter() {
        Map<Object, List<Object>> lines = orders().run("include", "details", "filter[product][some]", "Chai")
                .included("details", "quantity");
        assertThat(lines).containsOnlyKeys(1, 4, 7, 11);
        assertThat(lines.get(1)).containsExactlyInAnyOrder("12", "2");
        assertThat(lines.get(4)).containsExactlyInAnyOrder("3", "6");
        assertThat(lines.get(7)).containsExactlyInAnyOrder("24", "8");
        assertThat(lines.get(11)).containsExactlyInAnyOrder("5", "2");
    }

    @Test
    void anIncludedListIsRightOnEveryPage() {
        Map<Object, List<Object>> lines = orders().page(1, 3, "include", "details", "sort", "order_date").included("details", "quantity");
        assertThat(lines).containsOnlyKeys(4, 5, 6);
        assertThat(lines.get(5)).containsExactlyInAnyOrder("4", "2", "6");
        assertThat(lines.get(6)).containsExactly("1");
    }

    @Test
    void computationsAreRightOnEveryRow() {
        Backend.Rows rows = orders().run("include", "details_count,quantity_total,has_details,highest_price");
        assertThat(rows.values("details_count")).isEqualTo(byOrder(2, 3, 1, 2, 3, 1, 2, 2, 3, 1, 2, 2));
        assertThat(rows.values("quantity_total")).isEqualTo(byOrder(14, 31, 5, 9, 12, 1, 32, 31, 9, 10, 7, 11));
        assertThat(rows.values("has_details")).isEqualTo(byOrder(true, true, true, true, true, true, true, true, true, true, true, true));
        assertThat(rows.values("highest_price").get(1)).isEqualTo(Backend.normalize(31));
    }

    @Test
    void columnsAreReadFromTheRowAndFromARelation() {
        Backend.Rows rows = orders().run("fields", "id,freight", "include", "customer", "fields[customer]", "company_name");
        assertThat(rows.values("freight")).isEqualTo(byOrder(
                "29.46", "61.02", "12.5", "8.75", "140", null, "22", "45.3", "19.99", "33.1", "5", "70"));
        assertThat(rows.values("customer.company_name").get(7)).isEqualTo("100% Fruit_Market");
    }

    @Test
    void theClientErrorsAreTheSame() {
        assertThatThrownBy(() -> orders().run("filter[product]", "Chai"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessage("undeclared parameter: filter[product]; allowed: every, none, some");
        assertThatThrownBy(() -> orders().run("filter[nope]", "1"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessageStartingWith("undeclared parameter: filter[nope]; allowed: ");
        assertThatThrownBy(() -> orders().run("filter[order_date][between]", "2026-03-31,2026-02-01"))
                .isInstanceOf(InvalidFilterValueException.class)
                .hasMessage("expected from before to: 2026-03-31,2026-02-01");
        assertThatThrownBy(() -> orders().run("filter[status][gt]", "NEW"))
                .isInstanceOf(UnknownParameterException.class);
        assertThatThrownBy(() -> orders().run("sort", "nope"))
                .isInstanceOf(UnknownParameterException.class);
    }

    private Backend.DeclaredQuery employees() {
        return backend().query("employees")
                .filter("last_name", "lastName")
                .filter("manager", "manager.lastName")
                .filter("territory", "territories.name")
                .sort("last_name", "lastName")
                .include("subordinates", "subordinates")
                .include("territories", "territories")
                .count("subordinates_count", "subordinates")
                .field("id", "id")
                .defaultSort("last_name");
    }

    @Test
    void aRelationToItselfAndAManyToManyAreReadLikeAnyOther() {
        assertThat(employees().run().ids()).containsExactly(2, 5, 1, 4, 3);
        assertThat(employees().run("filter[manager]", "Buchanan").ids()).containsExactly(4, 3);
        assertThat(employees().run("filter[territory][some]", "Portland").ids()).containsExactly(5, 4);
        assertThat(employees().run("filter[territory][none]", "Portland").ids()).containsExactly(2, 1, 3);
        Backend.Rows rows = employees().run("include", "subordinates,territories,subordinates_count", "filter[last_name]", "Buchanan");
        assertThat(rows.included("subordinates", "lastName").get(2)).containsExactlyInAnyOrder("Suyama", "King");
        assertThat(rows.included("territories", "name").get(2)).containsExactlyInAnyOrder("Boston", "New York");
        assertThat(rows.values("subordinates_count").get(2)).isEqualTo(Backend.normalize(2));
    }

    @Test
    void aRelationOfAListIsIncludedWithItsLines() {
        Backend.Rows rows = backend().query("orders").include("details_product", "details.product").defaultSort("-order_date")
                .sort("order_date", "orderDate").run("include", "details_product", "sort", "order_date");
        assertThat(rows.included("details.product", "name").get(1)).containsExactlyInAnyOrder("Chai", "Ikura");
        assertThat(rows.included("details.product", "name").get(2)).containsExactlyInAnyOrder("Chang", "Konbu", "Carnarvon Tigers");
    }

    private Backend.DeclaredQuery customers() {
        return backend().query("customers")
                .filter("shipped", "orders.shippedDate")
                .anyMatchContains("search", "companyName", "contactName")
                .allMatchContains("search_all", "companyName", "contactName")
                .sort("company", "companyName")
                .include("orders", "orders")
                .countUnder("orders", "orders", "details_count", "details")
                .defaultSort("company");
    }

    @Test
    void aComputationUnderARelationIsGivenForEachItsRow() {
        Map<Object, List<Object>> counts = customers().run("include", "orders,orders.details_count").includedValues("orders", "details_count");
        assertThat(counts.get("ALFKI")).containsExactly("2", "3", "2");
        assertThat(counts.get("BONAP")).containsExactly("1", "2", "2");
        assertThat(counts.get("ERNSH")).containsExactly("3", "1");
        assertThat(counts.get("FRUIT")).containsExactly("2", "2", "3");
        assertThat(counts.get("HANAR")).containsExactly("1");
    }

    @Test
    void aGroupOfFieldsMatchesAnyOrAllOfThem() {
        assertThat(customers().run("filter[search]", "ar").ids()).containsExactlyInAnyOrder("ALFKI", "FRUIT", "HANAR");
        assertThat(customers().run("filter[search_all]", "ar").ids()).containsExactlyInAnyOrder("FRUIT", "HANAR");
    }

    @Test
    void anEmptyValueThroughAListSaysHowManyLines() {
        assertThat(customers().run("filter[shipped][some][null]", "true").ids()).containsExactlyInAnyOrder("BONAP", "ERNSH", "FRUIT");
        assertThat(customers().run("filter[shipped][none][null]", "true").ids()).containsExactlyInAnyOrder("ALFKI", "HANAR");
        assertThat(customers().run("filter[shipped][every][null]", "false").ids()).containsExactlyInAnyOrder("ALFKI", "HANAR");
    }

    @Test
    void aWrongDeclarationIsRefusedBeforeAnyUrlIsRead() {
        assertThatThrownBy(() -> backend().query("orders").sort("quantity", "details.quantity").run())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("a sort cannot go through a list: quantity");
        assertThatThrownBy(() -> backend().query("orders").include("freight", "freight").run())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("an include must be a relation: freight");
        assertThatThrownBy(() -> backend().query("orders").include("details", "details").relationFields("details", "quantity", "quantity").run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("fields of a relation to a list: details");
        assertThatThrownBy(() -> backend().query("orders").filter("status", "status").filter("status", "status").run())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("filter declared twice: status");
    }

    @Test
    void anUnknownSortOrIncludeIsIgnoredWhenTheDeclarationSaysSo() {
        Backend.DeclaredQuery lenient = backend().query("orders").sort("freight", "freight").include("customer", "customer")
                .ignoreUnknownSorts().ignoreUnknownIncludes().defaultSort("freight");
        assertThat(lenient.run("sort", "nope", "include", "nope").ids()).containsExactly(11, 4, 3, 9, 7, 1, 10, 8, 2, 12, 5, 6);
        assertThatThrownBy(() -> orders().run("include", "nope"))
                .isInstanceOf(UnknownParameterException.class)
                .hasMessageStartingWith("undeclared parameter: include=nope; allowed: ");
    }

    private Backend.DeclaredQuery lines() {
        return backend().query("order_details")
                .filter("category", "product.category.name")
                .filter("customer", "order.customer.id")
                .filterCompare("quantity_over", "quantity", Operator.GREATER_THAN)
                .sort("product", "product.name")
                .sort("order", "id.orderId")
                .include("product", "product")
                .include("order", "order")
                .defaultSort("order");
    }

    @Test
    void aTableWithATwoColumnKeyIsFilteredSortedAndPaged() {
        assertThat(lines().run().ids()).hasSize(24);
        assertThat(lines().run("filter[category]", "Seafood").ids())
                .containsExactlyInAnyOrder("1-4", "5-4", "9-4", "2-5", "8-5", "12-5", "2-7", "5-7", "9-7");
        assertThat(lines().run("filter[customer]", "FRUIT").ids())
                .containsExactlyInAnyOrder("7-1", "7-3", "8-5", "8-8", "9-4", "9-7", "9-2");
        assertThat(lines().run("filter[quantity_over]", "10").ids()).containsExactlyInAnyOrder("1-1", "2-5", "7-1", "8-5");
        assertThat(lines().page(0, 4, "filter[category]", "Seafood", "include", "product", "sort", "product,order").ids())
                .containsExactly("2-7", "5-7", "9-7", "1-4");
        assertThat(lines().run("include", "product", "filter[customer]", "HANAR").included("product", "name"))
                .isEqualTo(Map.of("10-6", List.of("Soy Sauce")));
    }

    @Test
    void anUnknownFilterIsIgnoredWhenTheDeclarationSaysSo() {
        assertThat(backend().query("orders").filter("status", "status").ignoreUnknownFilters()
                .run("filter[nope]", "1", "filter[status]", "NEW").ids()).containsExactlyInAnyOrder(4, 9, 12);
    }

    @Test
    void aFilterGoesThroughAManyToManyAndAListOfValues() {
        assertThat(backend().query("customers").filter("demographic", "demographics.id").sort("company", "companyName")
                .run("filter[demographic][some]", "RETAIL,WHOLE").ids())
                .containsExactlyInAnyOrder("ALFKI", "BONAP", "ERNSH", "FRUIT");
        Backend.DeclaredQuery products = backend().query("products").filter("tag", "tags")
                .filterCompare("tag_like", "tags", Operator.CONTAINS).sort("name", "name").defaultSort("name");
        assertThat(products.run("filter[tag][some]", "fish").ids()).containsExactly(7, 4, 5);
        assertThat(products.run("filter[tag][some]", "fish,premium").ids()).containsExactly(7, 4, 5, 8);
        assertThat(products.run("filter[tag_like]", "SAL").ids()).containsExactly(4, 6);
    }
}
