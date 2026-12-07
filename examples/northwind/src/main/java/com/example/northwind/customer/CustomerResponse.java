package com.example.northwind.customer;

import com.example.northwind.order.Order;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

public record CustomerResponse(
        String id,
        String companyName,
        String contactName,
        String country,
        String city,
        List<Placed> orders,
        List<Placed> shippedOrders) {

    public static CustomerResponse from(Customer customer) {
        Address address = customer.getAddress();
        return new CustomerResponse(
                customer.getId(),
                customer.getCompanyName(),
                customer.getContactName(),
                address.getCountry(),
                address.getCity(),
                Hibernate.isInitialized(customer.getOrders())
                        ? customer.getOrders().stream().map(Placed::from).toList()
                        : null,
                Hibernate.isInitialized(customer.getShippedOrders())
                        ? customer.getShippedOrders().stream().map(Placed::from).toList()
                        : null);
    }

    public record Placed(Integer id, LocalDate orderDate, BigDecimal freight) {

        static Placed from(Order order) {
            return new Placed(order.getId(), order.getOrderDate(), order.getFreight());
        }
    }
}
