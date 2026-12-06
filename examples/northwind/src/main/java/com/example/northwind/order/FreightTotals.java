package com.example.northwind.order;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;

interface FreightTotals {

    Map<String, BigDecimal> freightByCustomer(Specification<Order> where);
}
