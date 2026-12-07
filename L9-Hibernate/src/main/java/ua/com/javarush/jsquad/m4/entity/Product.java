package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;

/**
 * Товар — рядок таблиці {@code Products} з w3schools.
 * <p>
 * Тут показані всі популярні параметри {@code @Column}. Імена Java-полів свідомо
 * відрізняються від колонок ({@code title} ↔ {@code ProductName}): у Java свої
 * правила іменування, у БД — свої, а {@code @Column(name = ...)} їх зводить.
 * <p>
 * Зв'язки з Categories і Suppliers поки що мапимо як звичайні числа
 * ({@code categoryId}, {@code supplierId}). Справжні зв'язки між Entity
 * ({@code @ManyToOne}) — тема наступних лекцій.
 */
@Entity
@Table(name = "Products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ProductID")
    private Integer id;

    // length — максимальна довжина рядка, nullable — чи можна NULL
    @Column(name = "ProductName", length = 255, nullable = true)
    private String title;

    @Column(name = "SupplierID")
    private Integer supplierId;

    @Column(name = "CategoryID")
    private Integer categoryId;

    // «Фасування»: '10 boxes x 20 bags'
    @Column(name = "Unit")
    private String unit;

    // Колонка DOUBLE. Для грошей у новій схемі краще DECIMAL + BigDecimal,
    // але Entity має відповідати таблиці, яка вже є.
    @Column(name = "Price")
    private Double price;

    public Product() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Integer getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Integer supplierId) {
        this.supplierId = supplierId;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
    }

    public Double getPrice() {
        return price;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    @Override
    public String toString() {
        return "Product{id=" + id + ", title='" + title + "', unit='" + unit + "', price=" + price + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;

        Product product = (Product) o;
        return Objects.equals(id, product.id) && Objects.equals(title, product.title) && Objects.equals(supplierId, product.supplierId) && Objects.equals(categoryId, product.categoryId) && Objects.equals(unit, product.unit) && Objects.equals(price, product.price);
    }

    @Override
    public int hashCode() {
        int result = Objects.hashCode(id);
        result = 31 * result + Objects.hashCode(title);
        result = 31 * result + Objects.hashCode(supplierId);
        result = 31 * result + Objects.hashCode(categoryId);
        result = 31 * result + Objects.hashCode(unit);
        result = 31 * result + Objects.hashCode(price);
        return result;
    }


}
