package com.example.northwind.customer;

import com.example.northwind.order.Order;
import io.github.mkjosias.querybuilder.ParsedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CustomerResponse(
        String id,
        String companyName,
        String contactName,
        String country,
        String city,
        List<Placed> orders,
        List<Placed> shippedOrders) {

    public static CustomerResponse from(Customer customer) {
        return from(customer, null, null);
    }

    public static CustomerResponse from(Customer customer, ParsedQuery<Customer> query) {
        return from(
                customer,
                query.includes("orders") ? customer.getOrders() : null,
                query.includes("shippedOrders") ? customer.getShippedOrders() : null);
    }

    private static CustomerResponse from(Customer customer, List<Order> orders, List<Order> shippedOrders) {
        Address address = customer.getAddress();
        return new CustomerResponse(
                customer.getId(),
                customer.getCompanyName(),
                customer.getContactName(),
                address.getCountry(),
                address.getCity(),
                orders == null ? null : orders.stream().map(Placed::from).toList(),
                shippedOrders == null ? null : shippedOrders.stream().map(Placed::from).toList());
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
