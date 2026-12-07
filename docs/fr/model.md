---
aside: false
---

# Le modèle de l'exemple

Les pages de la documentation utilisent les entités de l'application Northwind (`examples/northwind`). Le schéma montre leurs relations ; le code complet des entités vient ensuite. `Order` a des relations vers `Employee`, `Shipper` et `Product` : ces trois entités sont dans le schéma, et leur code est seulement dans le dossier `examples/northwind`.

## Les 13 entités et leurs relations

```
┌──────────────────────────────────────────┐   ┌──────────────────────────────────────────┐
│ Customer                                 │   │ CustomerDemographic                      │
├──────────────────────────────────────────┤   ├──────────────────────────────────────────┤
│ id, companyName, contactName             │   │ id, description                          │
│ address : Address (embarqué)             │   ├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
│   street, city, region,                  │   │ customers ► Customer *                   │
│   postalCode, country                    │   └──────────────────────────────────────────┘
├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
│ orders ► Order *                         │   ┌──────────────────────────────────────────┐
│ shippedOrders ► Order *  (SHIPPED)       │   │ Employee                                 │
│ demographics ► CustomerDemographic *     │   ├──────────────────────────────────────────┤
└──────────────────────────────────────────┘   │ id, lastName, firstName                  │
                                               │ title, hireDate                          │
┌──────────────────────────────────────────┐   ├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
│ Order                                    │   │ manager ► Employee 1                     │
├──────────────────────────────────────────┤   │ subordinates ► Employee *                │
│ id, orderDate, shippedDate, freight      │   │ territories ► Territory *                │
│ trackingId, confirmedAt                  │   │ orders ► Order *                         │
│ status : NEW | SHIPPED | CANCELLED       │   └──────────────────────────────────────────┘
├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
│ customer ► Customer 1                    │   ┌──────────────────────────────────────────┐
│ employee ► Employee 1                    │   │ Territory                                │
│ shipper ► Shipper 1                      │   ├──────────────────────────────────────────┤
│ details ► OrderDetail *                  │   │ id, name                                 │
└──────────────────────────────────────────┘   ├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
                                               │ region ► Region 1 (obligatoire)          │
┌──────────────────────────────────────────┐   │ employees ► Employee *                   │
│ OrderDetail                              │   └──────────────────────────────────────────┘
├──────────────────────────────────────────┤
│ id = (orderId, productId)                │   ┌──────────────────────────────────────────┐
│ unitPrice, quantity, discount            │   │ Region                                   │
├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤   ├──────────────────────────────────────────┤
│ order ► Order 1 (obligatoire)            │   │ id, name                                 │
│ product ► Product 1 (obligatoire)        │   └──────────────────────────────────────────┘
└──────────────────────────────────────────┘
                                               ┌──────────────────────────────────────────┐
┌──────────────────────────────────────────┐   │ Shipper                                  │
│ Product                                  │   ├──────────────────────────────────────────┤
├──────────────────────────────────────────┤   │ id, companyName, phone                   │
│ id, name, unitPrice, rating              │   └──────────────────────────────────────────┘
│ unitsInStock, reorderLevel               │
│ tags : collection d'éléments             │   ┌──────────────────────────────────────────┐
│ kind : STANDARD | PERISHABLE             │   │ Category                                 │
├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤   ├──────────────────────────────────────────┤
│ supplier ► Supplier 1                    │   │ id, name, description                    │
│ category ► Category 1 (obligatoire)      │   ├┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┄┤
└──────────────────────────────────────────┘   │ products ► Product *                     │
                                               └──────────────────────────────────────────┘
┌──────────────────────────────────────────┐
│ PerishableProduct  (hérite de Product)   │   ┌──────────────────────────────────────────┐
├──────────────────────────────────────────┤   │ Supplier                                 │
│ shelfLifeDays                            │   ├──────────────────────────────────────────┤
└──────────────────────────────────────────┘   │ id, companyName, country                 │
                                               │ certifications : collection d'éléments   │
                                               └──────────────────────────────────────────┘
```

Chaque boîte est une entité : le haut donne ses champs, la partie en pointillés ses relations. `►` va vers l'entité liée, `*` veut dire « plusieurs » et `1` « une seule ». « (obligatoire) » vient de `optional = false` dans l'entité. `shippedOrders` est la même relation que `orders`, limitée aux commandes expédiées (`@SQLRestriction`).

## Le code des entités

### `Order`

```java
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
```

### `OrderDetail`

```java
package com.example.northwind.order;

import com.example.northwind.product.Product;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

@Entity
@Table(name = "order_details")
@FilterDef(name = "minQuantity", parameters = @ParamDef(name = "min", type = Integer.class))
public class OrderDetail {

    @EmbeddedId
    private OrderDetailId id;

    @MapsId("orderId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @MapsId("productId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(precision = 10, scale = 2)
    private BigDecimal unitPrice;

    private Integer quantity;

    @Column(precision = 3, scale = 2)
    private BigDecimal discount;

    protected OrderDetail() {}

    public OrderDetailId getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public Product getProduct() {
        return product;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getDiscount() {
        return discount;
    }
}
```

### `OrderDetailId`

```java
package com.example.northwind.order;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class OrderDetailId implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer orderId;

    private Integer productId;

    protected OrderDetailId() {}

    public Integer getOrderId() {
        return orderId;
    }

    public Integer getProductId() {
        return productId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof OrderDetailId that
                && Objects.equals(orderId, that.orderId)
                && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(orderId, productId);
    }
}
```

### `OrderStatus`

```java
package com.example.northwind.order;

public enum OrderStatus {
    NEW,
    SHIPPED,
    CANCELLED
}
```

### `Customer`

```java
package com.example.northwind.customer;

import com.example.northwind.order.Order;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    private String id;

    private String companyName;

    private String contactName;

    @Embedded
    private Address address;

    @OneToMany(mappedBy = "customer")
    private List<Order> orders = new ArrayList<>();

    @OneToMany(mappedBy = "customer")
    @SQLRestriction("status = 'SHIPPED'")
    private List<Order> shippedOrders = new ArrayList<>();

    @ManyToMany
    @JoinTable(
            name = "customer_customer_demo",
            joinColumns = @JoinColumn(name = "customer_id"),
            inverseJoinColumns = @JoinColumn(name = "customer_type_id"))
    private List<CustomerDemographic> demographics = new ArrayList<>();

    protected Customer() {}

    public String getId() {
        return id;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getContactName() {
        return contactName;
    }

    public Address getAddress() {
        return address;
    }

    public List<Order> getOrders() {
        return orders;
    }

    public List<Order> getShippedOrders() {
        return shippedOrders;
    }

    public List<CustomerDemographic> getDemographics() {
        return demographics;
    }
}
```

### `Address`

```java
package com.example.northwind.customer;

import jakarta.persistence.Embeddable;

@Embeddable
public class Address {

    private String street;

    private String city;

    private String region;

    private String postalCode;

    private String country;

    protected Address() {}

    public String getStreet() {
        return street;
    }

    public String getCity() {
        return city;
    }

    public String getRegion() {
        return region;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountry() {
        return country;
    }
}
```

