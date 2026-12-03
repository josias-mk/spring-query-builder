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
import static io.github.mkjosias.querybuilder.filter.FilterRules.contains;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.allMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.anyMatch;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.bind;
import static io.github.mkjosias.querybuilder.jpa.JpaUrlQuery.custom;

import com.example.northwind.customer.Address;
import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.product.Category;
import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.mkjosias.querybuilder.UrlQuery;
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
                    bind("customer", "customer.id"),
                    bind("customer_not", "customer.id").compare(IS_NOT),
                    bind("status"),
                    bind("tracking", "trackingId"),
                    UrlQuery.custom("confirmed_from", (raw, conversion) ->
                            field(Order::getConfirmedAt).atLeast(conversion.convert(raw, LocalDateTime.class))),
                    UrlQuery.custom("confirmed_to", (raw, conversion) ->
                            field(Order::getConfirmedAt).atMost(conversion.convert(raw, LocalDateTime.class))),
                    bind("country", "customer.address.country"),
                    bind("company", "customer.companyName").compare(CONTAINS),
                    bind("employee", "employee.lastName"),
                    bind("manager", "employee.manager.lastName"),
                    bind("senior", "employee.manager.manager.lastName"),
                    bind("shipper", "shipper.companyName"),
                    bind("product", "details.product.name"),
                    bind("category", "details.product.category.name"),
                    bind("freight_over", "freight").compare(GREATER_THAN),
                    bind("freight_under", "freight").compare(LESS_THAN),
                    bind("freight_min", "freight").compare(AT_LEAST),
                    bind("freight_max", "freight").compare(AT_MOST),
                    UrlQuery.custom("freight_range", (raw, conversion) -> {
                        String[] bounds = raw.split("\\.\\.", 2);
                        return field(ORDER_FREIGHT).between(new BigDecimal(bounds[0]), new BigDecimal(bounds[1]));
                    }),
                    UrlQuery.custom("ordered_from", (raw, conversion) ->
                            field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class))),
                    UrlQuery.custom("ordered_to", (raw, conversion) ->
                            field(Order::getOrderDate).atMost(conversion.convert(raw, LocalDate.class))),
                    UrlQuery.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty()),
                    UrlQuery.custom("no_shipper", (raw, conversion) -> field(Order::getShipper).isEmpty()),
                    UrlQuery.custom("no_employee", (raw, conversion) -> field(Order::getEmployee).isEmpty()),
                    UrlQuery.custom("big_or_unshipped", (raw, conversion) -> field(ORDER_FREIGHT)
                            .greaterThan(new BigDecimal("60"))
                            .or(field(Order::getShippedDate).isEmpty())),
                    UrlQuery.custom("french_and_big", (raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT).atLeast(new BigDecimal("20")))),
                    UrlQuery.custom("french_extreme", (raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT)
                                    .lessThan(new BigDecimal("10"))
                                    .or(field(ORDER_FREIGHT).greaterThan(new BigDecimal("60"))))),
                    UrlQuery.custom("davolio_or_big_alfki", (raw, conversion) -> field(ORDER_EMPLOYEE.then(Employee::getLastName))
                            .is("Davolio")
                            .or(field(ORDER_CUSTOMER_ID)
                                    .is("ALFKI")
                                    .and(field(ORDER_FREIGHT).greaterThan(new BigDecimal("50"))))))
            .sortable(
                    bind("order_date"),
                    bind("freight"),
                    bind("company", "customer.companyName"))
            .includable(
                    bind("customer"),
                    bind("employee"),
                    bind("shipper"),
                    bind("details"),
                    bind("employee_manager", "employee.manager"),
                    bind("details_product", "details.product"),
                    bind("details_product_category", "details.product.category"))
            .defaultSort("-order_date")
            .build();

    public static final JpaUrlQuery<Customer> CUSTOMERS = JpaUrlQuery.of(Customer.class)
            .filterable(
                    bind("company", "companyName").compare(CONTAINS),
                    bind("company_start", "companyName").compare(STARTS_WITH),
                    bind("company_end", "companyName").compare(ENDS_WITH),
                    bind("contact", "contactName").compare(CONTAINS),
                    bind("country", "address.country"),
                    bind("city", "address.city"),
                    bind("demographic", "demographics.id"),
                    anyMatch("search", contains("companyName"), contains("contactName")),
                    allMatch("search_all", contains("companyName"), contains("contactName")))
            .sortable(bind("company", "companyName"))
            .includable(
                    bind("orders"),
                    bind("demographics"))
            .defaultSort("company")
            .build();

    public static final JpaUrlQuery<Employee> EMPLOYEES = JpaUrlQuery.of(Employee.class)
            .filterable(
                    bind("last_name"),
                    bind("manager", "manager.lastName"),
                    UrlQuery.custom("no_manager", (raw, conversion) -> field(Employee::getManager).isEmpty()),
                    bind("territory", "territories.name"))
            .sortable(bind("last_name"))
            .includable(
                    bind("manager"),
                    bind("subordinates"),
                    bind("territories"))
            .defaultSort("last_name")
            .build();

    public static final JpaUrlQuery<Category> CATEGORIES = JpaUrlQuery.of(Category.class)
            .filterable(bind("name"))
            .sortable(bind("name"))
            .includable(bind("products"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<Supplier> SUPPLIERS = JpaUrlQuery.of(Supplier.class)
            .filterable(bind("certification", "certifications"))
            .sortable(bind("company", "companyName"))
            .includable(bind("certifications"))
            .defaultSort("company")
            .build();

    public static final JpaUrlQuery<Product> PRODUCTS = JpaUrlQuery.of(Product.class)
            .filterable(
                    bind("category", "category.name"),
                    bind("discontinued"),
                    bind("reorder_level"),
                    bind("reorder_over", "reorderLevel").compare(GREATER_THAN),
                    bind("rating_over", "rating").compare(GREATER_THAN),
                    bind("rating_min", "rating").compare(AT_LEAST),
                    bind("tag", "tags"),
                    bind("tag_like", "tags").compare(CONTAINS))
            .sortable(bind("name"))
            .includable(
                    bind("category"),
                    bind("tags"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<PerishableProduct> PERISHABLES = JpaUrlQuery.of(PerishableProduct.class)
            .filterable(
                    bind("category", "category.name"),
                    bind("shelf_over", "shelfLifeDays").compare(GREATER_THAN),
                    bind("tag", "tags"))
            .sortable(bind("name"))
            .includable(
                    bind("category"),
                    bind("tags"))
            .defaultSort("name")
            .build();

    public static final JpaUrlQuery<OrderDetail> ORDER_LINES = JpaUrlQuery.of(OrderDetail.class)
            .filterable(
                    bind("product", "product.name"),
                    bind("category", "product.category.name"),
                    bind("customer", "order.customer.id"),
                    bind("quantity_over", "quantity").compare(GREATER_THAN))
            .sortable(
                    bind("product", "product.name"),
                    bind("order", "id.orderId"))
            .includable(
                    bind("product"),
                    bind("order"))
            .defaultSort("order")
            .build();
}
