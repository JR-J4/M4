package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Замовлення — рядок таблиці {@code Orders} з w3schools.
 * <p>
 * Замаплено лише ті колонки, що потрібні для прикладу про каскадне видалення.
 * Головне тут — список рядків замовлення:
 * <pre>
 * Orders 1 ──── * OrderDetails      (OrderDetails.OrderID → Orders.OrderID)
 * </pre>
 * {@code cascade = CascadeType.ALL} — що робимо із замовленням, те й з його рядками
 * (зокрема {@code remove}). {@code orphanRemoval = true} — рядок, який прибрали
 * зі списку, стає «сиротою» і видаляється з БД.
 */
@Entity
@Table(name = "Orders")
public class Order {

    @Id
    @Column(name = "OrderID")
    private Integer id;

    @Column(name = "OrderDate")
    private LocalDate orderDate;

    // mappedBy = "order" — зовнішній ключ живе в OrderDetail.order, а не тут
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderDetail> details = new ArrayList<>();

    public Order() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
    }

    public List<OrderDetail> getDetails() {
        return details;
    }

    public void setDetails(List<OrderDetail> details) {
        this.details = details;
    }

    // details не друкуємо: це LAZY-колекція, поза сесією вона впаде з винятком
    @Override
    public String toString() {
        return "Order{id=" + id + ", orderDate=" + orderDate + "}";
    }
}
