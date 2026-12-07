package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Служба доставки — рядок таблиці {@code Shippers} з w3schools.
 * <p>
 * Мінімальна Entity: лише обов'язкові анотації.
 * <pre>
 * Таблиця Shippers               Клас Shipper
 * ---------------------          --------------------
 * ShipperID   INT  PK AI   →     Integer id
 * ShipperName VARCHAR(255) →     String  name
 * Phone       VARCHAR(255) →     String  phone
 * </pre>
 */
@Entity                       // «об'єкти цього класу зберігаються в БД»
@Table(name = "Shippers")     // клас Shipper, а таблиця Shippers — імена різні, тому @Table
public class Shipper {

    @Id                                                  // первинний ключ
    @GeneratedValue(strategy = GenerationType.IDENTITY)  // ключ генерує MySQL (AUTO_INCREMENT)
    @Column(name = "ShipperID")
    private Integer id;

    @Column(name = "ShipperName")
    private String name;

    // Поле і колонка називаються однаково (MySQL не розрізняє регістр імен колонок),
    // тож @Column можна не писати — Hibernate замапить phone → Phone сам
    private String phone;

    /** Hibernate створює об'єкти через конструктор без аргументів — він обов'язковий. */
    public Shipper() {
    }

    public Shipper(String name, String phone) {
        this.name = name;
        this.phone = phone;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    @Override
    public String toString() {
        return "Shipper{id=" + id + ", name='" + name + "', phone='" + phone + "'}";
    }
}
