package io.github.mkjosias.querybuilder.utils;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.condition.Operator.CONTAINS;
import static io.github.mkjosias.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.condition.Operator.IS_NOT;
import static io.github.mkjosias.querybuilder.condition.Operator.STARTS_WITH;
import static io.github.mkjosias.querybuilder.entry.Entries.property;
import static io.github.mkjosias.querybuilder.entry.Entries.rule;
import static io.github.mkjosias.querybuilder.filter.FilterRules.allMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.filter.FilterRules.eq;

import io.github.mkjosias.querybuilder.ParsedQuery;
import io.github.mkjosias.querybuilder.UrlQuery;
import io.github.mkjosias.querybuilder.condition.Condition;
import io.github.mkjosias.querybuilder.error.InvalidFilterValueException;
import io.github.mkjosias.querybuilder.model.Address;
import io.github.mkjosias.querybuilder.model.Customer;
import io.github.mkjosias.querybuilder.model.Order;
import io.github.mkjosias.querybuilder.request.Parameters;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.core.TypedPropertyPath;

public final class OrderQueries {

    private OrderQueries() {}

    private static final TypedPropertyPath<Order, Customer> CUSTOMER = TypedPropertyPath.of(Order::getCustomer);
    private static final TypedPropertyPath<Order, String> COUNTRY = CUSTOMER.then(Customer::getAddress).then(Address::getCountry);
    private static final TypedPropertyPath<Order, String> CITY = CUSTOMER.then(Customer::getAddress).then(Address::getCity);

    public static final UrlQuery<Order> ORDERS = UrlQuery.of(Order.class)
            .filterable(
                    property("customer", "customer.id"),
                    property("customer_semicolon", "customer.id").separator(";"),
                    property("company", "customer.companyName").compare(CONTAINS),
                    property("company_start", "customer.companyName").compare(STARTS_WITH),
                    property("company_end", "customer.companyName").compare(ENDS_WITH),
                    property("freight_over", "freight").compare(GREATER_THAN),
                    property("freight_not", "freight").compare(IS_NOT),
                    property("country", "customer.address.country"),
                    rule("search", anyMatch(contains("customer.companyName"), contains("employee.lastName"))),
                    rule("both", allMatch(eq("customer.id"), eq("customer.address.country"))),
                    rule("ordered_from", (raw, conversion) ->
                            field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class))),
                    rule("place", (raw, conversion) -> place(raw)))
            .sortable(
                    property("order_date"),
                    property("freight"))
            .includable(
                    property("customer"),
                    property("details"))
            .defaultSort("-order_date")
            .build();

    private static Condition<Order> place(String value) {
        String[] parts = value.split(":", 2);
        if (parts.length != 2) {
            throw new InvalidFilterValueException("place", "expected country:city, for example France:Lyon");
        }
        return field(COUNTRY).is(parts[0]).and(field(CITY).is(parts[1]));
    }

    public static ParsedQuery<Order> readAll(Map<String, List<String>> params) {
        return ORDERS.read(Parameters.of(params));
    }

    public static ParsedQuery<Order> read(String... keysAndValues) {
        Map<String, List<String>> params = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            params.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return ORDERS.read(Parameters.of(params));
    }
}
