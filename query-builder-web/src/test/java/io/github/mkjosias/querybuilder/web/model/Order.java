package io.github.mkjosias.querybuilder.web.model;

import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.Instant;

public class Order {

    private String status;
    private BigDecimal total;
    private Instant placedAt;
    @ManyToOne
    private Customer customer;

    public String getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public Instant getPlacedAt() {
        return placedAt;
    }

    public Customer getCustomer() {
        return customer;
    }
}
