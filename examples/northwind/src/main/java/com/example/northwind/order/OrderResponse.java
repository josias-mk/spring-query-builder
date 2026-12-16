package com.example.northwind.order;

import com.example.northwind.customer.CustomerResponse;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.Hibernate;

record OrderResponse(
        Integer id,
        LocalDate orderDate,
        @JsonInclude(JsonInclude.Include.ALWAYS) LocalDate shippedDate,
        BigDecimal freight,
        OrderStatus status,
        CustomerResponse customer,
        String employee,
        List<Line> details) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getShippedDate(),
                order.getFreight(),
                order.getStatus(),
                order.getCustomer() != null && Hibernate.isInitialized(order.getCustomer())
                        ? CustomerResponse.from(order.getCustomer())
                        : null,
                order.getEmployee() != null && Hibernate.isInitialized(order.getEmployee())
                        ? order.getEmployee().getLastName()
                        : null,
                Hibernate.isInitialized(order.getDetails())
                        ? order.getDetails().stream().map(Line::from).toList()
                        : null);
    }

    record Line(String product, BigDecimal unitPrice, Integer quantity, BigDecimal discount) {

        static Line from(OrderDetail detail) {
            return new Line(
                    Hibernate.isInitialized(detail.getProduct()) ? detail.getProduct().getName() : null,
                    detail.getUnitPrice(),
                    detail.getQuantity(),
                    detail.getDiscount());
        }
    }
}
