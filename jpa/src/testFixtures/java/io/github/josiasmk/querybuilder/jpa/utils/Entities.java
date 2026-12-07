package io.github.josiasmk.querybuilder.jpa.utils;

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
import io.github.josiasmk.querybuilder.jpa.audit.AuditBadge;
import io.github.josiasmk.querybuilder.jpa.audit.AuditCar;
import io.github.josiasmk.querybuilder.jpa.audit.AuditCircle;
import io.github.josiasmk.querybuilder.jpa.audit.AuditDocument;
import io.github.josiasmk.querybuilder.jpa.audit.AuditGarage;
import io.github.josiasmk.querybuilder.jpa.audit.AuditHolder;
import io.github.josiasmk.querybuilder.jpa.audit.AuditItem;
import io.github.josiasmk.querybuilder.jpa.audit.AuditMisc;
import io.github.josiasmk.querybuilder.jpa.audit.AuditNote;
import io.github.josiasmk.querybuilder.jpa.audit.AuditOwner;
import io.github.josiasmk.querybuilder.jpa.audit.AuditPair;
import io.github.josiasmk.querybuilder.jpa.audit.AuditProfile;
import io.github.josiasmk.querybuilder.jpa.audit.AuditScalar;
import io.github.josiasmk.querybuilder.jpa.audit.AuditShape;
import io.github.josiasmk.querybuilder.jpa.audit.AuditSquare;
import io.github.josiasmk.querybuilder.jpa.audit.AuditStored;
import io.github.josiasmk.querybuilder.jpa.audit.AuditTruck;
import io.github.josiasmk.querybuilder.jpa.audit.AuditVehicle;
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
            UnmappedFields.class,
            Shelf.class,
            ShelfItem.class,
            ShelfLabel.class,
            Crate.class,
            CrateItem.class,
            AuditScalar.class,
            AuditStored.class,
            AuditHolder.class,
            AuditPair.class,
            AuditOwner.class,
            AuditProfile.class,
            AuditBadge.class,
            AuditNote.class,
            AuditItem.class,
            AuditGarage.class,
            AuditVehicle.class,
            AuditCar.class,
            AuditTruck.class,
            AuditShape.class,
            AuditCircle.class,
            AuditSquare.class,
            AuditDocument.class,
            AuditMisc.class,
            AuditMisc.AuditFrozen.class);

    private Entities() {}
}
