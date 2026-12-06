package io.github.mkjosias.querybuilder.scenarios;

import static io.github.mkjosias.querybuilder.condition.Conditions.field;

import com.example.northwind.customer.Address;
import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.condition.Condition;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import org.springframework.data.core.TypedPropertyPath;

public final class RandomOrderConditions {

    public static final long SEED = 20261127L;
    public static final int ITERATIONS = 200;

    private static final TypedPropertyPath<Order, String> COUNTRY =
            TypedPropertyPath.of(Order::getCustomer).then(Customer::getAddress).then(Address::getCountry);
    private static final TypedPropertyPath<Order, String> COMPANY =
            TypedPropertyPath.of(Order::getCustomer).then(Customer::getCompanyName);
    private static final TypedPropertyPath<Order, String> EMPLOYEE_NAME =
            TypedPropertyPath.of(Order::getEmployee).then(Employee::getLastName);
    private static final TypedPropertyPath<Order, String> MANAGER_NAME =
            TypedPropertyPath.of(Order::getEmployee).then(Employee::getManager).then(Employee::getLastName);

    private static final List<String> AMOUNTS = List.of("0", "5.00", "8.75", "12.50", "19.99", "22.00", "33.10", "45.30", "70.00", "140.00", "200");
    private static final List<String> COUNTRIES = List.of("France", "Germany", "Austria", "Brazil", "Spain");
    private static final List<String> WORDS = List.of("fruit", "ha", "app", "%", "_", "ernst", "carnes");
    private static final List<String> NAMES = List.of("Fuller", "Buchanan", "Suyama", "King", "Davolio", "Nobody");
    private static final LocalDate ORIGIN = LocalDate.of(2026, 1, 1);

    public record Node(Condition<Order> condition, Predicate<Order> memory) {}

    private RandomOrderConditions() {}

    private static <T> T pick(Random random, List<T> values) {
        return values.get(random.nextInt(values.size()));
    }

    public static Node build(Random random, int depth) {
        if (depth == 0 || random.nextInt(3) == 0) {
            return leaf(random);
        }
        Node left = build(random, depth - 1);
        Node right = build(random, depth - 1);
        if (random.nextBoolean()) {
            return new Node(left.condition().and(right.condition()), left.memory().and(right.memory()));
        }
        return new Node(left.condition().or(right.condition()), left.memory().or(right.memory()));
    }

    private static Node leaf(Random random) {
        switch (random.nextInt(15)) {
            case 0 -> {
                BigDecimal bound = new BigDecimal(pick(random, AMOUNTS));
                return new Node(field(Order::getFreight).greaterThan(bound), order -> order.getFreight() != null && order.getFreight().compareTo(bound) > 0);
            }
            case 1 -> {
                BigDecimal bound = new BigDecimal(pick(random, AMOUNTS));
                return new Node(field(Order::getFreight).lessThan(bound), order -> order.getFreight() != null && order.getFreight().compareTo(bound) < 0);
            }
            case 2 -> {
                BigDecimal bound = new BigDecimal(pick(random, AMOUNTS));
                return new Node(field(Order::getFreight).atLeast(bound), order -> order.getFreight() != null && order.getFreight().compareTo(bound) >= 0);
            }
            case 3 -> {
                BigDecimal bound = new BigDecimal(pick(random, AMOUNTS));
                return new Node(field(Order::getFreight).atMost(bound), order -> order.getFreight() != null && order.getFreight().compareTo(bound) <= 0);
            }
            case 4 -> {
                BigDecimal first = new BigDecimal(pick(random, AMOUNTS));
                BigDecimal second = new BigDecimal(pick(random, AMOUNTS));
                BigDecimal low = first.min(second);
                BigDecimal high = first.max(second);
                return new Node(
                        field(Order::getFreight).between(low, high),
                        order -> order.getFreight() != null && order.getFreight().compareTo(low) >= 0 && order.getFreight().compareTo(high) <= 0);
            }
            case 5 -> {
                LocalDate bound = ORIGIN.plusDays(random.nextInt(210));
                return new Node(field(Order::getOrderDate).atLeast(bound), order -> !order.getOrderDate().isBefore(bound));
            }
            case 6 -> {
                LocalDate bound = ORIGIN.plusDays(random.nextInt(210));
                return new Node(field(Order::getOrderDate).atMost(bound), order -> !order.getOrderDate().isAfter(bound));
            }
            case 7 -> {
                return new Node(field(Order::getShippedDate).isEmpty(), order -> order.getShippedDate() == null);
            }
            case 8 -> {
                return new Node(field(Order::getShipper).isEmpty(), order -> order.getShipper() == null);
            }
            case 9 -> {
                return new Node(field(Order::getDetails).isEmpty(), order -> order.getDetails().isEmpty());
            }
            case 10 -> {
                String country = pick(random, COUNTRIES);
                return new Node(field(COUNTRY).is(country), order -> order.getCustomer().getAddress().getCountry().equals(country));
            }
            case 11 -> {
                String word = pick(random, WORDS);
                return new Node(
                        field(COMPANY).contains(word),
                        order -> order.getCustomer().getCompanyName().toLowerCase().contains(word));
            }
            case 12 -> {
                String name = pick(random, NAMES);
                return new Node(
                        field(EMPLOYEE_NAME).is(name),
                        order -> order.getEmployee() != null && order.getEmployee().getLastName().equals(name));
            }
            case 13 -> {
                String name = pick(random, NAMES);
                return new Node(
                        field(MANAGER_NAME).is(name),
                        order -> order.getEmployee() != null
                                && order.getEmployee().getManager() != null
                                && order.getEmployee().getManager().getLastName().equals(name));
            }
            default -> {
                return new Node(field(Order::getEmployee).isEmpty(), order -> order.getEmployee() == null);
            }
        }
    }
}
