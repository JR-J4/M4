package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Product;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate».
 * <p>
 * Тема: <b>способи налаштувати Hibernate</b> і отримати {@code SessionFactory}.
 * <p>
 * Hibernate має знати три речі:
 * <ol>
 *     <li><b>яка СУБД</b> — діалект і JDBC-драйвер;</li>
 *     <li><b>як підключитися</b> — url, username, password;</li>
 *     <li><b>як працювати</b> — show_sql, format_sql, hbm2ddl.auto…</li>
 * </ol>
 * Плюс <b>список Entity-класів</b>, щоб зіставити їх з таблицями.
 * <p>
 * Синтаксис — чотири способи:
 * <pre>{@code
 * // 1. hibernate.properties у classpath — читається автоматично
 * new Configuration().buildSessionFactory();
 *
 * // 2. hibernate.cfg.xml у classpath
 * new Configuration().configure().buildSessionFactory();
 *
 * // 3. XML з іншим ім'ям (наприклад, окремий для dev і prod)
 * new Configuration().configure("hibernate-dev.cfg.xml").buildSessionFactory();
 *
 * // 4. Прямо в коді
 * new Configuration()
 *         .setProperty(AvailableSettings.SHOW_SQL, true)
 *         .addAnnotatedClass(Shipper.class)
 *         .buildSessionFactory();
 * }</pre>
 * Способи комбінуються: {@code hibernate.properties} читається завжди, XML і код
 * перекривають його значення. У цьому модулі підключення лежить у
 * {@code hibernate.properties}, а XML і код лише додають своє — URL і пароль
 * не дублюються.
 * <p>
 * Діалект. У слайдах — таблиця діалектів ({@code MySQLDialect}, {@code PostgreSQLDialect}…).
 * Hibernate 6+ визначає діалект і драйвер <b>сам</b> за URL і версією сервера,
 * тож {@code hibernate.dialect} зазвичай не вказують. Старі класи на кшталт
 * {@code MySQL8Dialect} чи {@code Oracle10gDialect} видалені — лишились
 * {@code MySQLDialect}, {@code OracleDialect} тощо, які самі підлаштовуються під версію.
 * <p>
 * Аналогія з життя: налаштування нового телефону. Частина — із заводу
 * ({@code hibernate.properties}), частину перекриває профіль роботи (XML),
 * а щось ви вмикаєте вручну в налаштуваннях (код).
 * <p>
 * Реальне застосування: у Spring Boot ці ж параметри пишуть у
 * {@code application.properties} як {@code spring.jpa.*} / {@code spring.datasource.*},
 * а Spring сам створює фабрику. Принцип той самий.
 */
public class Example03_Configuration {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        // === БЛОК 1. hibernate.properties + addAnnotatedClass() ===
        // Сценарій: найпростіший старт. Відкрийте src/main/resources/hibernate.properties —
        // там URL, логін, пароль, show_sql. new Configuration() знайде файл сам.
        // Entity-класи передаємо в коді: addAnnotatedClass() на кожен клас.

        System.out.println("=== 1. hibernate.properties ===");

        Configuration fromProperties = new Configuration()
                .addAnnotatedClass(Shipper.class)
                .addAnnotatedClass(Product.class);

        countRows(fromProperties);
        // Hibernate:
        //     select
        //         count(*)
        //     from
        //         Shippers s1_0
        // ...
        // Служб доставки: 3, товарів: 77

        System.out.println();

        // === БЛОК 2. hibernate.cfg.xml ===
        // Сценарій: команда домовилась тримати всі налаштування в одному XML.
        // configure() читає hibernate.cfg.xml; Entity-класи там перелічені тегами
        // <mapping class="..."/>, тому addAnnotatedClass() не потрібен.
        // У XML вимкнено show_sql — SQL у консолі не буде.

        System.out.println("=== 2. hibernate.cfg.xml ===");

        Configuration fromXml = new Configuration().configure();

        countRows(fromXml);
        // Служб доставки: 3, товарів: 77

        System.out.println();

        // === БЛОК 3. Налаштування в коді ===
        // Сценарій: у тестах хочемо бачити SQL без форматування, одним рядком
        // і з підсвіткою. Перекриваємо параметри через setProperty().
        // Ключі краще брати з констант AvailableSettings, а не писати рядком —
        // так компілятор зловить одруківку.

        System.out.println("=== 3. Налаштування в коді ===");

        Configuration fromCode = new Configuration()
                .setProperty(AvailableSettings.SHOW_SQL, true)
                .setProperty(AvailableSettings.FORMAT_SQL, false)
                .setProperty(AvailableSettings.HIGHLIGHT_SQL, true)
                .addAnnotatedClass(Shipper.class)
                .addAnnotatedClass(Product.class);

        countRows(fromCode);
        // Hibernate: select count(*) from Shippers s1_0
        // Hibernate: select count(*) from Products p1_0
        // Служб доставки: 3, товарів: 77
    }

    /** Будує фабрику з переданої конфігурації і рахує рядки в двох таблицях. */
    private static void countRows(Configuration configuration) {
        try (SessionFactory factory = configuration.buildSessionFactory();
             Session session = factory.openSession()) {

            long shippers = session
                    .createSelectionQuery("select count(*) from Shipper", Long.class)
                    .getSingleResult();
            long products = session
                    .createSelectionQuery("select count(*) from Product", Long.class)
                    .getSingleResult();

            System.out.println("Служб доставки: " + shippers + ", товарів: " + products);

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
