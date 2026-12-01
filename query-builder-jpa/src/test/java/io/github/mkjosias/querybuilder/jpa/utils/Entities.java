package io.github.mkjosias.querybuilder.jpa.utils;

import com.example.northwind.customer.Customer;
import com.example.northwind.customer.CustomerDemographic;
import com.example.northwind.employee.Employee;
import com.example.northwind.employee.Region;
import com.example.northwind.employee.Territory;
import com.example.northwind.order.Order;
import com.example.northwind.order.OrderDetail;
import com.example.northwind.order.Shipper;
import com.example.northwind.product.Category;
import com.example.northwind.product.PerishableProduct;
import com.example.northwind.product.Product;
import com.example.northwind.product.Supplier;
import java.util.List;

final class Entities {

    static final List<Class<?>> ALL = List.of(
            Region.class,
            Territory.class,
            Employee.class,
            Customer.class,
            CustomerDemographic.class,
            Shipper.class,
            Supplier.class,
            Category.class,
            Product.class,
            PerishableProduct.class,
            Order.class,
            OrderDetail.class,
            UnmappedFields.class);

    private Entities() {}
}
