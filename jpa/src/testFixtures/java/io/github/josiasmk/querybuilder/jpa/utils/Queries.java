package io.github.josiasmk.querybuilder.jpa.utils;

import static io.github.josiasmk.querybuilder.condition.Conditions.field;
import static io.github.josiasmk.querybuilder.condition.Operator.AT_LEAST;
import static io.github.josiasmk.querybuilder.condition.Operator.AT_MOST;
import static io.github.josiasmk.querybuilder.condition.Operator.CONTAINS;
import static io.github.josiasmk.querybuilder.condition.Operator.ENDS_WITH;
import static io.github.josiasmk.querybuilder.condition.Operator.GREATER_THAN;
import static io.github.josiasmk.querybuilder.condition.Operator.IS_NOT;
import static io.github.josiasmk.querybuilder.condition.Operator.LESS_THAN;
import static io.github.josiasmk.querybuilder.condition.Operator.STARTS_WITH;
import static io.github.josiasmk.querybuilder.filter.FilterRules.contains;
import static io.github.josiasmk.querybuilder.QueryDeclaration.allMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.anyMatch;
import static io.github.josiasmk.querybuilder.QueryDeclaration.bind;
import static io.github.josiasmk.querybuilder.jpa.Jpa.custom;

import com.example.northwind.customer.Address;
import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.product.Category;
import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import io.github.josiasmk.querybuilder.QueryDeclaration;
import io.github.josiasmk.querybuilder.jpa.Jpa;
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

    public static final QueryDeclaration<Order, ?> ORDERS = QueryDeclaration.of(Jpa.model(Order.class))
            .filterables(
                    bind("customer", "customer.id"),
                    bind("customer_not", "customer.id").compare(IS_NOT),
                    bind("status"),
                    bind("tracking", "trackingId"),
                    QueryDeclaration.custom("confirmed_from", (raw, conversion) ->
                            field(Order::getConfirmedAt).atLeast(conversion.convert(raw, LocalDateTime.class))),
                    QueryDeclaration.custom("confirmed_to", (raw, conversion) ->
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
                    QueryDeclaration.custom("freight_range", (raw, conversion) -> {
                        String[] bounds = raw.split("\\.\\.", 2);
                        return field(ORDER_FREIGHT).between(new BigDecimal(bounds[0]), new BigDecimal(bounds[1]));
                    }),
                    QueryDeclaration.custom("ordered_from", (raw, conversion) ->
                            field(Order::getOrderDate).atLeast(conversion.convert(raw, LocalDate.class))),
                    QueryDeclaration.custom("ordered_to", (raw, conversion) ->
                            field(Order::getOrderDate).atMost(conversion.convert(raw, LocalDate.class))),
                    QueryDeclaration.custom("not_shipped", (raw, conversion) -> field(Order::getShippedDate).isEmpty()),
                    QueryDeclaration.custom("no_shipper", (raw, conversion) -> field(Order::getShipper).isEmpty()),
                    QueryDeclaration.custom("no_employee", (raw, conversion) -> field(Order::getEmployee).isEmpty()),
                    QueryDeclaration.custom("big_or_unshipped", (raw, conversion) -> field(ORDER_FREIGHT)
                            .greaterThan(new BigDecimal("60"))
                            .or(field(Order::getShippedDate).isEmpty())),
                    QueryDeclaration.custom("french_and_big", (raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT).atLeast(new BigDecimal("20")))),
                    QueryDeclaration.custom("french_extreme", (raw, conversion) -> field(ORDER_COUNTRY)
                            .is("France")
                            .and(field(ORDER_FREIGHT)
                                    .lessThan(new BigDecimal("10"))
                                    .or(field(ORDER_FREIGHT).greaterThan(new BigDecimal("60"))))),
                    QueryDeclaration.custom("davolio_or_big_alfki", (raw, conversion) -> field(ORDER_EMPLOYEE.then(Employee::getLastName))
                            .is("Davolio")
                            .or(field(ORDER_CUSTOMER_ID)
                                    .is("ALFKI")
                                    .and(field(ORDER_FREIGHT).greaterThan(new BigDecimal("50"))))))
            .sortables(
                    bind("order_date"),
                    bind("freight"),
                    bind("company", "customer.companyName"))
            .includables(
                    bind("customer"),
                    bind("employee"),
                    bind("shipper"),
                    bind("details"),
                    bind("employee_manager", "employee.manager"),
                    bind("details_product", "details.product"),
                    bind("details_product_category", "details.product.category"))
            .defaultSort("-order_date")
            .build();

    public static final QueryDeclaration<Customer, ?> CUSTOMERS = QueryDeclaration.of(Jpa.model(Customer.class))
            .filterables(
                    bind("company", "companyName").compare(CONTAINS),
                    bind("company_start", "companyName").compare(STARTS_WITH),
                    bind("company_end", "companyName").compare(ENDS_WITH),
                    bind("contact", "contactName").compare(CONTAINS),
                    bind("country", "address.country"),
                    bind("city", "address.city"),
                    bind("demographic", "demographics.id"),
                    anyMatch("search", contains("companyName"), contains("contactName")),
                    allMatch("search_all", contains("companyName"), contains("contactName")))
            .sortables(bind("company", "companyName"))
            .includables(
                    bind("orders"),
                    bind("demographics"))
            .defaultSort("company")
            .build();

    public static final QueryDeclaration<Employee, ?> EMPLOYEES = QueryDeclaration.of(Jpa.model(Employee.class))
            .filterables(
                    bind("last_name"),
                    bind("manager", "manager.lastName"),
                    QueryDeclaration.custom("no_manager", (raw, conversion) -> field(Employee::getManager).isEmpty()),
                    bind("territory", "territories.name"))
            .sortables(bind("last_name"))
            .includables(
                    bind("manager"),
                    bind("subordinates"),
                    bind("territories"))
            .defaultSort("last_name")
            .build();

    public static final QueryDeclaration<Category, ?> CATEGORIES = QueryDeclaration.of(Jpa.model(Category.class))
            .filterables(bind("name"))
            .sortables(bind("name"))
            .includables(bind("products"))
            .defaultSort("name")
            .build();

    public static final QueryDeclaration<Supplier, ?> SUPPLIERS = QueryDeclaration.of(Jpa.model(Supplier.class))
            .filterables(bind("certification", "certifications"))
            .sortables(bind("company", "companyName"))
            .includables(bind("certifications"))
            .defaultSort("company")
            .build();

    public static final QueryDeclaration<Product, ?> PRODUCTS = QueryDeclaration.of(Jpa.model(Product.class))
            .filterables(
                    bind("category", "category.name"),
                    bind("discontinued"),
                    bind("reorder_level"),
                    bind("reorder_over", "reorderLevel").compare(GREATER_THAN),
                    bind("rating_over", "rating").compare(GREATER_THAN),
                    bind("rating_min", "rating").compare(AT_LEAST),
                    bind("tag", "tags"),
                    bind("tag_like", "tags").compare(CONTAINS))
            .sortables(bind("name"))
            .includables(
                    bind("category"),
                    bind("tags"))
            .defaultSort("name")
            .build();

    public static final QueryDeclaration<PerishableProduct, ?> PERISHABLES = QueryDeclaration.of(Jpa.model(PerishableProduct.class))
            .filterables(
                    bind("category", "category.name"),
                    bind("shelf_over", "shelfLifeDays").compare(GREATER_THAN),
                    bind("tag", "tags"))
            .sortables(bind("name"))
            .includables(
                    bind("category"),
                    bind("tags"))
            .defaultSort("name")
            .build();

    public static final QueryDeclaration<OrderDetail, ?> ORDER_LINES = QueryDeclaration.of(Jpa.model(OrderDetail.class))
            .filterables(
                    bind("product", "product.name"),
                    bind("category", "product.category.name"),
                    bind("customer", "order.customer.id"),
                    bind("quantity_over", "quantity").compare(GREATER_THAN))
            .sortables(
                    bind("product", "product.name"),
                    bind("order", "id.orderId"))
            .includables(
                    bind("product"),
                    bind("order"))
            .defaultSort("order")
            .build();
}
