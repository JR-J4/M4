package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import ua.com.javarush.jsquad.m4.entity.Customer;

import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>NativeQuery</b> — звичайний SQL усередині Hibernate.
 * <p>
 * Якщо HQL не вистачає (специфічна функція MySQL, складний звіт, хінт для індексу),
 * пишуть «рідний» SQL через {@code createNativeQuery()}. Hibernate все одно
 * перетворить рядки на Entity, якщо передати клас.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * session.createNativeQuery("SELECT * FROM Customers WHERE Country = :c", Customer.class)
 *        .setParameter("c", "France")
 *        .list();
 * }</pre>
 * Різниця з HQL: тут імена <b>таблиць і колонок</b> ({@code Customers}, {@code Country}),
 * а не класів і полів. І запит прив'язаний до конкретної СУБД.
 * <p>
 * Аналогія з життя: перекладач (HQL) зазвичай зручніший, але інколи простіше
 * сказати фразу мовою оригіналу (SQL).
 * <p>
 * Реальне застосування: звіти з віконними функціями, {@code JSON_*}-функції MySQL,
 * запити, які адміністратор БД уже оптимізував вручну.
 */
public class Example08_NativeQuery {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. SQL → Entity ===
            // Сценарій: клієнти з Франції. SQL пишемо самі, а Hibernate мапить
            // кожен рядок на об'єкт Customer за анотаціями @Column.
            // SELECT * обов'язковий: Entity потрібні всі її колонки.

            List<Customer> french = session.createNativeQuery("""
                            SELECT *
                            FROM Customers
                            WHERE Country = :country
                            ORDER BY CustomerName""", Customer.class)
                    .setParameter("country", "France")
                    .list();
            System.out.println("Клієнтів з Франції: " + french.size());
            french.stream().limit(3).forEach(System.out::println);
            // Клієнтів з Франції: 11
            // Customer{id=7, name='Blondel père et fils', city='Strasbourg', country='France'}
            // Customer{id=9, name='Bon app'', city='Marseille', country='France'}
            // Customer{id=18, name='Du monde entier', city='Nantes', country='France'}

            System.out.println();

            // === БЛОК 2. SQL-функція MySQL, якої немає в HQL ===
            // Сценарій: звіт «замовлення по місяцях». DATE_FORMAT — суто MySQL,
            // тому NativeQuery. Результат — не Entity, а масив значень.

            List<Object[]> byMonth = session.createNativeQuery("""
                            SELECT DATE_FORMAT(OrderDate, '%Y-%m') AS month, COUNT(*) AS orders
                            FROM Orders
                            GROUP BY month
                            ORDER BY month""", Object[].class)
                    .list();
            for (Object[] row : byMonth) {
                System.out.println(row[0] + "  " + row[1]);
            }
            // 1996-07  22
            // 1996-08  25
            // ...
            // 1997-01  33
            // 1997-02  11

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
