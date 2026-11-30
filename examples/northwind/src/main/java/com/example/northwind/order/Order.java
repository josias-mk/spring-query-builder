package com.example.northwind.order;

import com.example.northwind.customer.Customer;
import com.example.northwind.employee.Employee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import org.hibernate.annotations.Filter;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@Table(name = "orders")
@FilterDef(name = "minFreight", parameters = @ParamDef(name = "min", type = BigDecimal.class))
@Filter(name = "minFreight", condition = "freight >= :min")
public class Order {

    @Id
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shipper_id")
    private Shipper shipper;

    private LocalDate orderDate;

    private LocalDate shippedDate;

    @Column(precision = 10, scale = 2)
    private BigDecimal freight;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private UUID trackingId;

    private LocalDateTime confirmedAt;

    @OneToMany(mappedBy = "order")
    @Filter(name = "minQuantity", condition = "quantity >= :min")
    private Set<OrderDetail> details = new LinkedHashSet<>();

    protected Order() {}

    public Integer getId() {
        return id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Employee getEmployee() {
        return employee;
    }

    public Shipper getShipper() {
        return shipper;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public LocalDate getShippedDate() {
        return shippedDate;
    }

    public BigDecimal getFreight() {
        return freight;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public UUID getTrackingId() {
        return trackingId;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public Set<OrderDetail> getDetails() {
        return details;
    }
}
