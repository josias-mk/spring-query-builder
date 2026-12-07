package io.github.josiasmk.querybuilder.utils;

import static io.github.josiasmk.querybuilder.QueryDeclaration.allMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.QueryDeclaration.custom;
import static io.github.josiasmk.querybuilder.condition.Conditions.field;
import static io.github.josiasmk.querybuilder.condition.Operator.CONTAINS;
import static io.github.josiasmk.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.condition.Operator.IS_NOT;
import static io.github.josiasmk.querybuilder.condition.Operator.STARTS_WITH;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.filter.FilterRules.eq;

import io.github.josiasmk.querybuilder.BaseQuery;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.condition.Condition;
import io.github.josiasmk.querybuilder.error.InvalidFilterValueException;
import io.github.josiasmk.querybuilder.model.Address;
import io.github.josiasmk.querybuilder.model.Customer;
import io.github.josiasmk.querybuilder.model.Order;
import io.github.josiasmk.querybuilder.request.Parameters;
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

    public static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Order.class)
            .filterables(
                    bind("customer", "customer.id"),
                    bind("customer_semicolon", "customer.id").separator(";"),
                    bind("company", "customer.companyName").compare(CONTAINS),
                    bind("company_start", "customer.companyName").compare(STARTS_WITH),
                    bind("company_end", "customer.companyName").compare(ENDS_WITH),
                    bind("freight_over", "freight").compare(GREATER_THAN),
                    bind("freight_not", "freight").compare(IS_NOT),
                    bind("country", "customer.address.country"),
                    anyMatch("search", contains("customer.companyName"), contains("employee.lastName")),
                    allMatch("both", eq("customer.id"), eq("customer.address.country")),
                    custom("ordered_from", (raw, conversion) ->
                            field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class))),
                    custom("place", (raw, conversion) -> place(raw)))
            .sortables(
                    bind("order_date"),
                    bind("freight"))
            .includables(
                    bind("customer"),
                    bind("details"))
            .defaultSort("-order_date")
            .build();

    private static Condition<Order> place(String value) {
        String[] parts = value.split(":", 2);
        if (parts.length != 2) {
            throw new InvalidFilterValueException("place", "expected country:city, for example France:Lyon");
        }
        return field(COUNTRY).is(parts[0]).and(field(CITY).is(parts[1]));
    }

    public static BaseQuery<Order> readAll(Map<String, List<String>> params) {
        return ORDERS.read(Parameters.of(params));
    }

    public static BaseQuery<Order> read(String... keysAndValues) {
        Map<String, List<String>> params = new HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            params.put(keysAndValues[i], List.of(keysAndValues[i + 1]));
        }
        return ORDERS.read(Parameters.of(params));
    }
}
