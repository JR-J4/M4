package ua.com.javarush.jsquad.m4;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Table;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Product;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate».
 * <p>
 * Тема: <b>анотації мапінгу</b> — {@code @Entity}, {@code @Table}, {@code @Id},
 * {@code @GeneratedValue}, {@code @Column}.
 * <p>
 * <table border="1">
 *   <tr><th>Анотація</th><th>Де</th><th>Що каже Hibernate</th></tr>
 *   <tr><td>{@code @Entity}</td><td>клас</td><td>об'єкти цього класу зберігаються в БД</td></tr>
 *   <tr><td>{@code @Table(name, schema)}</td><td>клас</td><td>ім'я таблиці (якщо не збігається з ім'ям класу)</td></tr>
 *   <tr><td>{@code @Id}</td><td>поле</td><td>первинний ключ</td></tr>
 *   <tr><td>{@code @GeneratedValue}</td><td>поле</td><td>ключ генерується автоматично</td></tr>
 *   <tr><td>{@code @Column(name, length, nullable, unique)}</td><td>поле</td><td>ім'я та властивості колонки</td></tr>
 * </table>
 * <p>
 * Синтаксис:
 * <pre>{@code
 * @Entity
 * @Table(name = "Products")
 * public class Product {
 *
 *     @Id
 *     @GeneratedValue(strategy = GenerationType.IDENTITY)
 *     @Column(name = "ProductID")
 *     private Integer id;
 *
 *     @Column(name = "ProductName", length = 255, nullable = true)
 *     private String title;
 * }
 * }</pre>
 * Вимоги до Entity: конструктор без аргументів, не {@code final}, є поле з {@code @Id}.
 * Поля без анотацій теж мапляться — на колонку з таким самим ім'ям.
 * Щоб поле НЕ потрапило в БД, його позначають {@code @Transient}.
 * <p>
 * Примітка: у лекції імпорти {@code javax.persistence.*} — з Hibernate 6 пакет
 * називається {@code jakarta.persistence.*}. Також у слайдах {@code session.get()} —
 * у Hibernate 7 його замінив стандартний JPA-метод {@code session.find()}.
 * <p>
 * Аналогія з життя: анотації — це наліпки на коробках під час переїзду:
 * «кухня, полиця 2». Вантажникам (Hibernate) не треба питати — усе написано на коробці.
 * <p>
 * Реальне застосування: кожен клас моделі в бекенді — замовлення, користувач, товар —
 * це Entity з такими анотаціями.
 */
public class Example02_EntityAnnotations {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = new Configuration()
                .addAnnotatedClass(Product.class)
                .buildSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. Пошук за первинним ключем ===
            // Сценарій: покупець відкрив картку товару з id = 38 — найдорожчий товар
            // магазину. Подивіться в консоль: у SQL — імена колонок з @Column
            // (ProductName, Price), а в Java ми бачимо поля title і price.

            Product product = session.find(Product.class, 38);
            System.out.println(product);
            // Hibernate:
            //     select
            //         p1_0.ProductID,
            //         p1_0.CategoryID,
            //         p1_0.Price,
            //         p1_0.SupplierID,
            //         p1_0.ProductName,
            //         p1_0.Unit
            //     from
            //         Products p1_0
            //     where
            //         p1_0.ProductID=?
            // Product{id=38, title='Côte de Blaye', unit='12 - 75 cl bottles', price=263.5}

            System.out.println();

            // === БЛОК 2. Запису немає — повертається null ===
            // Сценарій: користувач відкрив старе посилання на товар, якого вже немає.
            // find() не кидає виняток, а повертає null — це треба перевіряти,
            // інакше буде NullPointerException.

            Product missing = session.find(Product.class, 999);

            if (missing == null) {
                System.out.println("Товар 999 не знайдено — показуємо сторінку 404");
            }
            // Товар 999 не знайдено — показуємо сторінку 404

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 3. Анотації не збігаються з таблицею — hbm2ddl.auto=validate ===
        // Сценарій: колега перейменував поле і помилився в @Column: "ProductTitle"
        // замість "ProductName". Режим validate (див. hibernate.properties) перевіряє
        // кожну Entity ще під час buildSessionFactory() — помилка видна одразу
        // на старті застосунку, а не через тиждень у продакшні.

        try (SessionFactory factory = new Configuration()
                .addAnnotatedClass(BrokenProduct.class)
                .buildSessionFactory()) {

            System.out.println("Сюди не дійдемо: SessionFactory не створиться");

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
        // Помилка Hibernate: SchemaManagementException
        // Schema validation: missing column [ProductTitle] in table [Products]
    }

    /**
     * Свідомо зламана Entity для блоку 3: колонки {@code ProductTitle} у таблиці немає.
     * <p>
     * {@code name = "BrokenProduct"} — ім'я Entity для HQL; воно має бути унікальним,
     * бо на ту саму таблицю вже вказує {@link Product}.
     */
    @Entity(name = "BrokenProduct")
    @Table(name = "Products")
    static class BrokenProduct {

        @Id
        @Column(name = "ProductID")
        private Integer id;

        @Column(name = "ProductTitle")   // помилка: такої колонки немає
        private String title;

        BrokenProduct() {
        }
    }
}
