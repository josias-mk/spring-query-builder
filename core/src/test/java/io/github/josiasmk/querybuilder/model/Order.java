package io.github.josiasmk.querybuilder.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class Order {

    private Integer id;

    private Customer customer;

    private Employee employee;

    private LocalDate orderDate;

    private BigDecimal freight;

    private List<OrderDetail> details;

    public Integer getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Employee getEmployee() {
        return employee;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public BigDecimal getFreight() {
        return freight;
    }

    public List<OrderDetail> getDetails() {
        return details;
    }
}
