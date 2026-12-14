package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import ua.com.javarush.jsquad.m4.entity.Employee;
import ua.com.javarush.jsquad.m4.entity.Product;

import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>сторінки ({@code LIMIT}/{@code OFFSET}) і сортування</b>.
 * <p>
 * Сортування пишуть прямо в HQL: {@code order by}, {@code asc}/{@code desc},
 * кілька полів через кому. А сторінки — окремими методами:
 * <ul>
 *     <li>{@code setFirstResult(n)} — аналог {@code OFFSET}: скільки рядків пропустити;</li>
 *     <li>{@code setMaxResults(n)} — аналог {@code LIMIT}: скільки рядків повернути.</li>
 * </ul>
 * Синтаксис:
 * <pre>{@code
 * session.createQuery("from Product order by price desc, name", Product.class)
 *        .setFirstResult(10)   // OFFSET 10
 *        .setMaxResults(5)     // LIMIT 5
 *        .list();
 * }</pre>
 * Аналогія з життя: видача в пошуковику — 10 результатів на сторінку,
 * кнопки «1 2 3 … далі».
 * <p>
 * Реальне застосування: таблиці в адмінках, каталоги товарів, стрічки новин —
 * усе, що показують порціями.
 */
public class Example05_PagingSorting {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. order by: asc, desc, кілька полів ===
            // Сценарій: три найстарші співробітники (ювілеї, пенсія), а при однаковій
            // даті народження — за прізвищем.

            List<Employee> employees = session.createQuery(
                            "from Employee order by birthDate asc, lastName asc", Employee.class)
                    .setMaxResults(3)
                    .list();
            employees.forEach(System.out::println);
            // SQL: ... order by e1_0.BirthDate, e1_0.LastName limit ?
            // Employee{id=10, Adam West, birthDate=1928-09-19}
            // Employee{id=2, Andrew Fuller, birthDate=1952-02-19}
            // Employee{id=5, Steven Buchanan, birthDate=1955-03-04}

            System.out.println();

            // === БЛОК 2. Посторінковий каталог ===
            // Сценарій: каталог товарів, 5 штук на сторінку, від найдорожчого.
            // Номер сторінки «прийшов» від користувача — рахуємо OFFSET самі.

            int pageSize = 5;
            for (int page = 1; page <= 2; page++) {
                List<Product> products = session.createQuery(
                                "from Product order by price desc", Product.class)
                        .setFirstResult((page - 1) * pageSize)   // OFFSET
                        .setMaxResults(pageSize)                 // LIMIT
                        .list();
                System.out.println("Сторінка " + page + ":");
                products.forEach(p -> System.out.println("  " + p));
            }
            // SQL: ... order by p1_0.Price desc limit ?,?   ← MySQL-форма LIMIT offset, count
            // Сторінка 1:
            //   Product{id=38, name='Côte de Blaye', price=318.84}
            //   Product{id=29, name='Thüringer Rostbratwurst', price=123.79}
            //   Product{id=9, name='Mishi Kobe Niku', price=92.15}
            //   Product{id=20, name='Sir Rodney's Marmalade', price=81.0}
            //   Product{id=18, name='Carnarvon Tigers', price=62.5}
            // Сторінка 2:
            //   Product{id=43, name='Ipoh Coffee', price=55.66}
            //   Product{id=59, name='Raclette Courdavault', price=55.0}
            //   Product{id=51, name='Manjimup Dried Apples', price=53.0}
            //   Product{id=62, name='Tarte au sucre', price=49.3}
            //   Product{id=28, name='Rössle Sauerkraut', price=45.6}

            System.out.println();

            // === БЛОК 3. Скільки всього сторінок ===
            // Сценарій: щоб намалювати «1 2 3 … 16», треба знати загальну кількість.
            // Окремий запит count — це агрегатна функція (детально в прикладі 6).

            Long total = session.createQuery("select count(*) from Product", Long.class)
                    .uniqueResult();
            long pages = (total + pageSize - 1) / pageSize;
            System.out.println("Товарів: " + total + ", сторінок по " + pageSize + ": " + pages);
            // Товарів: 77, сторінок по 5: 16

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
