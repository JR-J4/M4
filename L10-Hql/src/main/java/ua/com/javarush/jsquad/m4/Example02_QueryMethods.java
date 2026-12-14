package ua.com.javarush.jsquad.m4;

import org.hibernate.ScrollableResults;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.query.Query;
import ua.com.javarush.jsquad.m4.entity.Product;

import java.util.stream.Stream;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>методи {@code Query}</b> — {@code stream()}, {@code scroll()}, {@code executeUpdate()}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * try (Stream<Product> s = query.stream()) { ... }           // JPA: getResultStream()
 * try (ScrollableResults<Product> sr = query.scroll()) {     // курсор по результату
 *     while (sr.next()) { Product p = sr.get(); }
 * }
 * int rows = session.createMutationQuery("update ...").executeUpdate();
 * }</pre>
 * Примітка: у лекції {@code executeUpdate()} викликають на звичайному {@code Query}.
 * Зараз для {@code update}/{@code delete} є окремий {@code createMutationQuery()}, а
 * {@code createQuery()} лишили для {@code select}.
 * <p>
 * Аналогія з життя: {@code list()} — принести з складу всі коробки одразу;
 * {@code stream()} — конвеєр, коробки їдуть по одній; {@code scroll()} — пульт,
 * яким можна перемотувати вперед і назад.
 * <p>
 * Реальне застосування: {@code stream()}/{@code scroll()} — експорт великих звітів,
 * щоб не тримати мільйон об'єктів у пам'яті; {@code executeUpdate()} — масові
 * зміни («підняти всі ціни на 10%») одним запитом без завантаження об'єктів.
 */
public class Example02_QueryMethods {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. stream() — потік замість списку ===
            // Сценарій: потрібні перші 3 товари категорії 1, назви великими літерами.
            // Stream тримає відкритий ResultSet, тому його ОБОВ'ЯЗКОВО закривати —
            // try-with-resources.

            try (Stream<Product> stream = session.createQuery(
                    "from Product where categoryId = 1 order by id", Product.class).stream()) {
                stream.limit(3)
                        .map(p -> p.getName().toUpperCase())
                        .forEach(System.out::println);
            }
            // CHAIS
            // CHANG
            // GUARANÁ FANTÁSTICA

            System.out.println();

            // === БЛОК 2. scroll() — «просунутий ітератор» ===
            // Сценарій: переглядаємо товари з id > 70 вперед і назад, не завантажуючи
            // список у пам'ять. ScrollableResults — теж ресурс, закриваємо.

            Query<Product> query = session.createQuery(
                    "from Product where id > 70 order by id", Product.class);

            try (ScrollableResults<Product> scroll = query.scroll()) {
                scroll.first();
                System.out.println("first():      " + scroll.get());

                scroll.scroll(3);
                System.out.println("scroll(3):    " + scroll.get() + ", рядок №" + scroll.getRowNumber());

                scroll.previous();
                System.out.println("previous():   " + scroll.get());

                scroll.last();
                System.out.println("last():       " + scroll.get() + ", рядок №" + scroll.getRowNumber());

                scroll.position(1);
                System.out.println("position(1):  " + scroll.get());
            }
            // first():      Product{id=71, name='Fløtemysost', price=21.5}
            // scroll(3):    Product{id=74, name='Longlife Tofu', price=9.5}, рядок №3
            // previous():   Product{id=73, name='Röd Kaviar', price=15.0}
            // last():       Product{id=77, name='Original Frankfurter grüne Soße', price=13.0}, рядок №6
            // position(1):  Product{id=71, name='Fløtemysost', price=21.5}
            //   ↑ getRowNumber() рахує з 0, а position() — з 1

            System.out.println();

            // === БЛОК 3. executeUpdate() — update одним запитом ===
            // Сценарій: постачальник 1 підняв ціни на 10%. Не треба завантажувати
            // кожен товар і викликати сетер — одним HQL-update змінюємо всі рядки.
            // Зміни даних — тільки в транзакції. Наприкінці rollback(): w3schools не чіпаємо.

            Transaction transaction = session.beginTransaction();
            try {
                Double before = session.createQuery(
                        "select price from Product where id = 1", Double.class).uniqueResult();

                int updated = session.createMutationQuery(
                                "update Product set price = price * 1.1 where supplierId = :supplier")
                        .setParameter("supplier", 1)
                        .executeUpdate();

                Double after = session.createQuery(
                        "select price from Product where id = 1", Double.class).uniqueResult();

                System.out.println("Оновлено рядків: " + updated);
                System.out.println("Ціна товару 1: " + before + " → " + after);
            } finally {
                transaction.rollback();
                System.out.println("rollback(): ціни повернулися");
            }
            // Hibernate:
            //     update Products p1_0
            //     set Price=(p1_0.Price*1.1)
            //     where p1_0.SupplierID=?
            // Оновлено рядків: 3
            // Ціна товару 1: 24.2 → 26.62
            // rollback(): ціни повернулися

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
