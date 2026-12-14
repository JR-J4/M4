package ua.com.javarush.jsquad.m4.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.NamedQuery;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Співробітник — рядок таблиці {@code Employees} з w3schools.
 * <p>
 * Колонки {@code Photo} і {@code Notes} не мапимо: Entity не зобов'язана
 * описувати всі колонки таблиці, лише ті, що потрібні програмі.
 * <p>
 * Над класом — іменовані запити (NamedQuery). Їх розбирає {@code Example07_NamedQueries}.
 * Hibernate перевіряє їх синтаксис ще під час створення {@code SessionFactory}:
 * помилка в HQL виявиться одразу при старті, а не в момент виклику.
 */
@Entity
@Table(name = "Employees")
@NamedQuery(name = "Employee_FindById",
        query = "from Employee where id = :id")
@NamedQuery(name = "Employee_FindAll",
        query = "from Employee order by lastName")
@NamedQuery(name = "Employee_FindBornAfter",
        query = "from Employee where birthDate > :date order by birthDate")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "EmployeeID")
    private Integer id;

    @Column(name = "FirstName")
    private String firstName;

    @Column(name = "LastName")
    private String lastName;

    // Колонка DATE ↔ LocalDate: Hibernate перетворює сам, без @Temporal
    @Column(name = "BirthDate")
    private LocalDate birthDate;

    public Employee() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    @Override
    public String toString() {
        return "Employee{id=" + id + ", " + firstName + " " + lastName + ", birthDate=" + birthDate + "}";
    }
}
