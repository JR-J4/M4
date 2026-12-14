package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Employee;
import ua.com.javarush.jsquad.m4.entity.Order;

import java.time.LocalDate;
import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>join у HQL</b> через залежні сутності ({@code @ManyToOne}).
 * <p>
 * Клас {@link Order} має поле {@code employee} типу {@link Employee}. Тому в HQL можна
 * «йти по крапці»: {@code o.employee.lastName} — і Hibernate сам допише {@code JOIN}.
 * Це називається <b>неявний join</b>. Можна написати й явний: {@code join o.employee e}.
 * Умову {@code ON} писати не треба — Hibernate знає її з {@code @JoinColumn}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * from Order where employee.lastName = 'King'                       // неявний join
 * select distinct o.employee from Order o where o.orderDate < :d     // повернути «батька»
 * from Order o join o.customer c where c.country = 'Germany'         // явний join
 * update Order set employee = :boss where employee is null           // присвоїти об'єкт
 * }</pre>
 * Примітка: у лекції приклади на класі {@code EmployeeTask} (задачі співробітників).
 * Тут та сама схема на w3schools: {@code Order} — «задача», {@code Employee} — виконавець.
 * <p>
 * Аналогія з життя: у SQL ви кажете «візьми таблицю замовлень, приклей таблицю
 * співробітників, де номери збігаються». У HQL — «прізвище менеджера замовлення».
 * Як склеїти — Hibernate знає сам.
 * <p>
 * Реальне застосування: «замовлення клієнта», «задачі співробітника», «товари
 * категорії» — усі фільтри по пов'язаних сутностях.
 */
public class Example03_JoinHql {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. Перша ситуація: задачі конкретного співробітника ===
            // Сценарій: керівник хоче бачити всі замовлення Роберта Кінга.
            // SQL:  SELECT o.* FROM Orders o JOIN Employees e ON o.EmployeeID = e.EmployeeID
            //       WHERE e.LastName = 'King'
            // HQL — без JOIN і без ON:

            List<Order> kingOrders = session.createQuery(
                            "from Order where employee.lastName = 'King' order by orderDate", Order.class)
                    .list();
            System.out.println("Замовлень у King: " + kingOrders.size());
            System.out.println("Перше: " + kingOrders.getFirst());
            // Hibernate сам дописав JOIN:
            //     select o1_0.OrderID, o1_0.CustomerID, o1_0.EmployeeID, o1_0.OrderDate, o1_0.ShipperID
            //     from Orders o1_0
            //     join Employees e1_0 on e1_0.EmployeeID=o1_0.EmployeeID
            //     where e1_0.LastName='King'
            //     order by o1_0.OrderDate
            // Замовлень у King: 14
            // Перше: Order{id=10289, orderDate=1996-08-26, shipperId=3}

            System.out.println();

            // === БЛОК 2. Друга ситуація: співробітники з «простроченими» замовленнями ===
            // Сценарій: замовлення, оформлені до 1996-07-10, вважаємо простроченими.
            // Хто з менеджерів за них відповідає? В одного менеджера може бути кілька
            // таких замовлень — тому distinct. Повертаємо не Order, а поле employee.
            // SQL:  SELECT DISTINCT e.* FROM Orders o JOIN Employees e ON ...
            //       WHERE o.OrderDate < '1996-07-10'

            List<Employee> late = session.createQuery("""
                            select distinct o.employee
                            from Order o
                            where o.orderDate < :deadline""", Employee.class)
                    .setParameter("deadline", LocalDate.of(1996, 7, 10))
                    .list();
            late.forEach(System.out::println);
            // SQL: select distinct e1_0.EmployeeID, e1_0.BirthDate, ... from Orders o1_0
            //      join Employees e1_0 on e1_0.EmployeeID=o1_0.EmployeeID where o1_0.OrderDate<?
            // Employee{id=3, Janet Leverling, birthDate=1963-08-30}
            // Employee{id=4, Margaret Peacock, birthDate=1958-09-19}
            // Employee{id=5, Steven Buchanan, birthDate=1955-03-04}
            // Employee{id=6, Michael Suyama, birthDate=1963-07-02}

            System.out.println();

            // === БЛОК 3. Явний join ===
            // Сценарій: замовлення клієнтів з Німеччини разом з назвою клієнта.
            // Тут потрібні поля з двох сутностей, тож пишемо join з аліасом c
            // і повертаємо масив Object[]: [дата, назва клієнта].

            List<Object[]> german = session.createQuery("""
                            select o.orderDate, c.name
                            from Order o
                            join o.customer c
                            where c.country = 'Germany'
                            order by o.orderDate""", Object[].class)
                    .setMaxResults(3)
                    .list();
            for (Object[] row : german) {
                System.out.println(row[0] + "  " + row[1]);
            }
            // 1996-07-29  Frankenversand
            // 1996-08-05  QUICK-Stop
            // 1996-08-09  Morgenstern Gesundkost

            System.out.println();

            // === БЛОК 4. Третя ситуація: update з об'єктом як параметром ===
            // Сценарій: призначимо всі непризначені замовлення на віцепрезидента Фуллера.
            // SQL:  UPDATE Orders SET EmployeeID = 2 WHERE EmployeeID IS NULL
            // У класі Order немає поля employeeId — є поле employee типу Employee.
            // Тому параметром передаємо не число 2, а об'єкт Employee.
            // У w3schools усі замовлення призначені, тож спершу «звільняємо» замовлення
            // співробітника King, а потім передаємо їх Фуллеру. Усе в транзакції з rollback().

            Transaction transaction = session.beginTransaction();
            try {
                Employee king = session.find(Employee.class, 7);
                Employee boss = session.find(Employee.class, 2);

                int unassigned = session.createMutationQuery(
                                "update Order set employee = null where employee = :king")
                        .setParameter("king", king)
                        .executeUpdate();
                System.out.println("Знято з King: " + unassigned);

                int assigned = session.createMutationQuery(
                                "update Order set employee = :boss where employee is null")
                        .setParameter("boss", boss)
                        .executeUpdate();
                System.out.println("Призначено на " + boss.getLastName() + ": " + assigned);
            } finally {
                transaction.rollback();
                System.out.println("rollback(): замовлення повернулися до King");
            }
            // SQL: update Orders o1_0 set o1_0.EmployeeID=null where o1_0.EmployeeID=?
            // Знято з King: 14
            // Призначено на Fuller: 14
            // rollback(): замовлення повернулися до King

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
