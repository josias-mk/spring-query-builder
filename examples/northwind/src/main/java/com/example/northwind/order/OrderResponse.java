package com.example.northwind.order;

import com.example.northwind.customer.CustomerResponse;
import io.github.mkjosias.querybuilder.ParsedQuery;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record OrderResponse(
        Integer id,
        LocalDate orderDate,
        LocalDate shippedDate,
        BigDecimal freight,
        OrderStatus status,
        CustomerResponse customer,
        List<Line> details) {

    static OrderResponse from(Order order, ParsedQuery<Order> query) {
        return new OrderResponse(
                order.getId(),
                order.getOrderDate(),
                order.getShippedDate(),
                order.getFreight(),
                order.getStatus(),
                query.includes("customer") && order.getCustomer() != null
                        ? CustomerResponse.from(order.getCustomer())
                        : null,
                query.includes("details")
                        ? order.getDetails().stream().map(Line::from).toList()
                        : null);
    }

    record Line(BigDecimal unitPrice, Integer quantity, BigDecimal discount) {

        static Line from(OrderDetail detail) {
            return new Line(detail.getUnitPrice(), detail.getQuantity(), detail.getDiscount());
        }
    }
}
