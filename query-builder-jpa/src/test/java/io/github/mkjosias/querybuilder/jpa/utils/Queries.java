package io.github.mkjosias.querybuilder.jpa.utils;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;
import static io.github.mkjosias.querybuilder.condition.Operator.AT_LEAST;
import static io.github.mkjosias.querybuilder.condition.Operator.AT_MOST;
import static io.github.mkjosias.querybuilder.condition.Operator.CONTAINS;
import static io.github.mkjosias.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.mkjosias.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.mkjosias.querybuilder.condition.Operator.IS_NOT;
import static io.github.mkjosias.querybuilder.condition.Operator.LESS_THAN;
import static io.github.mkjosias.querybuilder.condition.Operator.STARTS_WITH;
import static io.github.mkjosias.querybuilder.filter.FilterRules.allMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.anyMatch;
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.property;
import static io.github.mkjosias.querybuilder.jpa.JpaEntries.rule;
import static io.github.mkjosias.querybuilder.jpa.JpaRules.byCondition;

import com.example.northwind.customer.Address;
import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.product.Category;
import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.mkjosias.querybuilder.jpa.JpaUrlQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.core.TypedPropertyPath;

public final class Queries {

    private Queries() {}

    private static final TypedPropertyPath<Order, Customer> ORDER_CUSTOMER = TypedPropertyPath.of(Order::getCustomer);
    private static final TypedPropertyPath<Order, Employee> ORDER_EMPLOYEE = TypedPropertyPath.of(Order::getEmployee);
    private static final TypedPropertyPath<Order, String> ORDER_COUNTRY =
            ORDER_CUSTOMER.then(Customer::getAddress).then(Address::getCountry);
    private static final TypedPropertyPath<Order, String> ORDER_CUSTOMER_ID = ORDER_CUSTOMER.then(Customer::getId);
    private static final TypedPropertyPath<Order, BigDecimal> ORDER_FREIGHT = TypedPropertyPath.of(Order::getFreight);

    public static final JpaUrlQuery<Order> ORDERS = JpaUrlQuery.of(Order.class)
            .filterable(
                    property("customer", "customer.id"),
                    property("customer_not", "customer.id").compare(IS_NOT),
                    property("status"),
                    property("tracking", "trackingId"),
                    rule("confirmed_from", byCondition((raw, conversion) ->
                            field(Order::getConfirmedAt).atLeast(conversion.convert(raw, LocalDateTime.class)))),
                    rule("confirmed_to", byCondition((raw, conversion) ->
                            field(Order::getConfirmedAt).atMost(conversion.convert(raw, LocalDateTime.class)))),
                    property("country", "customer.address.country"),
                    property("company", "customer.companyName").compare(CONTAINS),
                    property("employee", "employee.lastName"),
                    property("manager", "employee.manager.lastName"),
                    property("senior", "employee.manager.manager.lastName"),
                    property("shipper", "shipper.companyName"),
                    property("product", "details.product.name"),
                    property("category", "details.product.category.name"),
                    property("freight_over", "freight").compare(GREATER_THAN),
                    property("freight_under", "freight").compare(LESS_THAN),
                    property("freight_min", "freight").compare(AT_LEAST),
                    property("freight_max", "freight").compare(AT_MOST),
                    rule("freight_range", byCondition((raw, conversion) -> {
                        String[] bounds = raw.split("\\.\\.", 2);
                        return field(ORDER_FREIGHT).between(new BigDecimal(bounds[0]), new BigDecimal(bounds[1]));
                    })),
                    rule("ordered_from", byCondition((raw, conversion) ->
                            field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class)))),
                    rule("ordered_to", byCondition((raw, conversion) ->
                            field(Order::getOrderDate).atMost(conversion.convert(raw, LocalDate.class)))),
                    rule("not_shipped", byCondition((raw, conversion) -> field(Order::getShippedDate).isEmpty())),
                    rule("no_shipper", byCondition((raw, conversion) -> field(Order::getShipper).isEmpty())),
                    rule("no_employee", byCondition((raw, conversion) -> field(Order::getEmployee).isEmpty())),
                    rule("big_or_unshipped", byCondition((raw, conversion) -> field(ORDER_FREIGHT)
                            .greaterThan(new BigDecimal("60"))
                            .or(field(Order::getShippedDate).isEmpty()))),
                    rule("french_and_big", byCondition((raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT).atLeast(new BigDecimal("20"))))),
                    rule("french_extreme", byCondition((raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT)
                                    .lessThan(new BigDecimal("10"))
                                    .or(field(ORDER_FREIGHT).greaterThan(new BigDecimal("60")))))),
                    rule("davolio_or_big_alfki", byCondition((raw, conversion) -> field(ORDER_EMPLOYEE.then(Employee::getLastName))
                            .is("Davolio")
                            .or(field(ORDER_CUSTOMER_ID)
                                    .is("ALFKI")
                                    .and(field(ORDER_FREIGHT).greaterThan(new BigDecimal("50")))))))
            .sortable(
                    property("order_date"),
                    property("freight"),
                    property("company", "customer.companyName"))
            .includable(
                    property("customer"),
                    property("employee"),
                    property("shipper"),
                    property("details"),
                    property("employee_manager", "employee.manager"),
                    property("details_product", "details.product"),
                    property("details_product_category", "details.product.category"))
            .defaultSort("-order_date")
            .build();

    public static final JpaUrlQuery<Customer> CUSTOMERS = JpaUrlQuery.of(Customer.class)
            .filterable(
                    property("company", "companyName").compare(CONTAINS),
                    property("company_start", "companyName").compare(STARTS_WITH),
                    property("company_end", "companyName").compare(ENDS_WITH),
                    property("contact", "contactName").compare(CONTAINS),
                    property("country", "address.country"),
                    property("city", "address.city"),
                    property("demographic", "demographics.id"),
                    rule("search", anyMatch(contains("companyName"), contains("contactName"))),
                    rule("search_all", allMatch(contains("companyName"), contains("contactName"))))
            .sortable(property("company", "companyName"))
            .includable(
                    property("orders"),
                    property("demographics"))
            .defaultSort("company")
            .build();

    public static final JpaUrlQuery<Employee> EMPLOYEES = JpaUrlQuery.of(Employee.class)
            .filterable(
                    property("last_name"),
                    property("manager", "manager.lastName"),
                    rule("no_manager", byCondition((raw, conversion) -> field(Employee::getManager).isEmpty())),
                    property("territory", "territories.name"))
            .sortable(property("last_name"))
            .includable(
                    property("manager"),
                    property("subordinates"),
                    property("territories"))
            .defaultSort("last_name")
            .build();

    public static final JpaUrlQuery<Category> CATEGORIES = JpaUrlQuery.of(Category.class)
            .filterable(property("name"))
            .sortable(property("name"))
            .includable(property("products"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<Supplier> SUPPLIERS = JpaUrlQuery.of(Supplier.class)
            .filterable(property("certification", "certifications"))
            .sortable(property("company", "companyName"))
            .includable(property("certifications"))
            .defaultSort("company")
            .build();

    public static final JpaUrlQuery<Product> PRODUCTS = JpaUrlQuery.of(Product.class)
            .filterable(
                    property("category", "category.name"),
                    property("discontinued"),
                    property("reorder_level"),
                    property("reorder_over", "reorderLevel").compare(GREATER_THAN),
                    property("rating_over", "rating").compare(GREATER_THAN),
                    property("rating_min", "rating").compare(AT_LEAST),
                    property("tag", "tags"),
                    property("tag_like", "tags").compare(CONTAINS))
            .sortable(property("name"))
            .includable(
                    property("category"),
                    property("tags"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<PerishableProduct> PERISHABLES = JpaUrlQuery.of(PerishableProduct.class)
            .filterable(
                    property("category", "category.name"),
                    property("shelf_over", "shelfLifeDays").compare(GREATER_THAN),
                    property("tag", "tags"))
            .sortable(property("name"))
            .includable(
                    property("category"),
                    property("tags"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<OrderDetail> ORDER_LINES = JpaUrlQuery.of(OrderDetail.class)
            .filterable(
                    property("product", "product.name"),
                    property("category", "product.category.name"),
                    property("customer", "order.customer.id"),
                    property("quantity_over", "quantity").compare(GREATER_THAN))
            .sortable(
                    property("product", "product.name"),
                    property("order", "id.orderId"))
            .includable(
                    property("product"),
                    property("order"))
            .defaultSort("order")
            .build();
}
