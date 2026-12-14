package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Замовлення — рядок таблиці {@code Orders} з w3schools.
 * <p>
 * Тут уперше з'являються <b>залежні сутності</b>. У таблиці {@code Orders} лежать
 * лише числа {@code CustomerID} і {@code EmployeeID}, а в класі — посилання на
 * цілі об'єкти {@link Customer} і {@link Employee}:
 * <pre>
 * Таблиця Orders                  Клас Order
 * ----------------------          ---------------------------
 * OrderID    INT  PK       →      Integer   id
 * CustomerID INT  FK       →      Customer  customer   (@ManyToOne)
 * EmployeeID INT  FK       →      Employee  employee   (@ManyToOne)
 * OrderDate  DATE          →      LocalDate orderDate
 * ShipperID  INT  FK       →      Integer   shipperId  (звичайне число)
 * </pre>
 * {@code @ManyToOne} — «багато замовлень посилаються на одного співробітника».
 * {@code @JoinColumn} — з якої колонки брати id. Решту Hibernate візьме з анотацій
 * {@code Employee}. У лекції це клас {@code EmployeeTask} з полем {@code employee}.
 * <p>
 * {@code fetch = LAZY}: співробітника не завантажувати, доки до нього не звернулись.
 * Детально про lazy loading — у наступних лекціях.
 */
@Entity
@Table(name = "Orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "OrderID")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "CustomerID")
    private Customer customer;

    // nullable = true — замовлення може бути ще ні на кого не призначене (як у лекції)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "EmployeeID", nullable = true)
    private Employee employee;

    @Column(name = "OrderDate")
    private LocalDate orderDate;

    @Column(name = "ShipperID")
    private Integer shipperId;

    public Order() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Customer getCustomer() {
        return customer;
    }

    public void setCustomer(Customer customer) {
        this.customer = customer;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
    }

    public Integer getShipperId() {
        return shipperId;
    }

    public void setShipperId(Integer shipperId) {
        this.shipperId = shipperId;
    }

    // customer і employee в toString() не друкуємо: це LAZY-зв'язки, і звернення
    // до них поза сесією впало б з LazyInitializationException
    @Override
    public String toString() {
        return "Order{id=" + id + ", orderDate=" + orderDate + ", shipperId=" + shipperId + "}";
    }
}
