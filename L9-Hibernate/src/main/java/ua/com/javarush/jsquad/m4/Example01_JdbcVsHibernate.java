package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Shipper;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate».
 * <p>
 * Тема: <b>навіщо потрібен ORM</b> — одна й та сама задача через JDBC і через Hibernate.
 * <p>
 * ORM (Object-Relational Mapping) — відображення таблиць на класи: кожній таблиці
 * відповідає клас, кожному рядку — об'єкт, кожній колонці — поле. Код працює з
 * об'єктами, а SQL пише й виконує фреймворк.
 * <p>
 * Історично було три підходи:
 * <ol>
 *     <li>об'єкт сам себе зберігає і сам оновлює свої поля з БД (EJB Entity Beans);</li>
 *     <li>об'єкт уміє себе зберегти, але не ініціює це сам;</li>
 *     <li>об'єкт містить <b>лише дані</b>, а зберігає й завантажує його хтось інший.</li>
 * </ol>
 * Переміг третій: «дурний» об'єкт ({@link Shipper}) + Hibernate, який знає, як його зберегти.
 * Як мапити — описують анотації JPA (Java Persistence API) — це специфікація,
 * а Hibernate — її найпопулярніша реалізація плюс власні додаткові можливості.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * try (SessionFactory factory = new Configuration()
 *         .addAnnotatedClass(Shipper.class)
 *         .buildSessionFactory();
 *      Session session = factory.openSession()) {
 *
 *     Shipper shipper = session.find(Shipper.class, 2);   // SELECT ... WHERE ShipperID = ?
 * }
 * }</pre>
 * Аналогія з життя: JDBC — ви самі пакуєте посилку, пишете адресу, несете на пошту
 * й заповнюєте декларацію. ORM — кур'єр: віддали річ, усе інше він зробить сам.
 * <p>
 * Реальне застосування: майже кожен Java-бекенд (Spring Data JPA під капотом — Hibernate).
 * JDBC лишається для складних звітів, масових операцій і там, де потрібен повний контроль над SQL.
 * <p>
 * {@code SessionFactory} — «фабрика сесій», важка, одна на застосунок.
 * {@code Session} — легка, одна на одну операцію (як {@code Connection} у JDBC).
 * Обидві закриваються, тож — try-with-resources.
 */
public class Example01_JdbcVsHibernate {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        // === БЛОК 1. JDBC: усе руками ===
        // Сценарій: оператор складу хоче побачити контакти служби доставки №2.
        // У JDBC ми самі пишемо SQL, самі ставимо параметр і самі
        // перекладаємо кожну колонку ResultSet у поле об'єкта.

        System.out.println("=== JDBC ===");

        // Тут URL і пароль — лише заради порівняння; у модулі вони живуть у hibernate.properties
        String sql = """
                SELECT ShipperID, ShipperName, Phone
                FROM Shippers
                WHERE ShipperID = ?
                """;

        try (Connection connection = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/w3schools", "w3", "w3");
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, 2);

            try (ResultSet results = statement.executeQuery()) {
                if (results.next()) {
                    // Ручний мапінг: колонка → поле. Таблиця має 20 колонок — 20 рядків коду
                    Shipper shipper = new Shipper();
                    shipper.setId(results.getInt("ShipperID"));
                    shipper.setName(results.getString("ShipperName"));
                    shipper.setPhone(results.getString("Phone"));

                    System.out.println(shipper);
                }
            }
        } catch (SQLException e) {
            HibernateUtil.explain(e);
            return;
        }
        // Shipper{id=2, name='United Package', phone='(503) 555-3199'}

        System.out.println();

        // === БЛОК 2. Hibernate: ті самі дані одним рядком ===
        // Сценарій той самий. Але тепер ми не пишемо ні SQL, ні мапінг:
        // Hibernate прочитав анотації класу Shipper і сам згенерував запит
        // (його видно в консолі завдяки hibernate.show_sql=true).

        System.out.println("=== Hibernate ===");

        try (SessionFactory factory = new Configuration()
                .addAnnotatedClass(Shipper.class)   // «ось клас, який треба мапити»
                .buildSessionFactory();
             Session session = factory.openSession()) {

            Shipper shipper = session.find(Shipper.class, 2);
            System.out.println(shipper);
            // WARN: HHH10001002: Using built-in connection pool (not intended for production use)
            //   ↑ це нормально: у навчальному прикладі Hibernate бере свій простий пул з'єднань,
            //     у реальному проєкті підключають HikariCP (пули — тема лекції 8)
            // Hibernate:
            //     select
            //         s1_0.ShipperID,
            //         s1_0.ShipperName,
            //         s1_0.phone
            //     from
            //         Shippers s1_0
            //     where
            //         s1_0.ShipperID=?
            // Shipper{id=2, name='United Package', phone='(503) 555-3199'}

            System.out.println();

            // === БЛОК 3. Список об'єктів ===
            // Сценарій: на сторінці оформлення замовлення треба показати всі служби
            // доставки. Запит пишемо не до таблиці, а до класу: "from Shipper"
            // (це HQL — детально на наступній лекції). Результат — уже List<Shipper>.

            List<Shipper> shippers = session
                    .createSelectionQuery("from Shipper order by name", Shipper.class)
                    .getResultList();

            shippers.forEach(System.out::println);
            // Shipper{id=3, name='Federal Shipping', phone='(503) 555-9931'}
            // Shipper{id=1, name='Speedy Express', phone='(503) 555-9831'}
            // Shipper{id=2, name='United Package', phone='(503) 555-3199'}

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
