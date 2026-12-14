package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Review;

import java.util.List;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>м'яке видалення (soft delete)</b> — рядок не стирається, а позначається
 * як видалений.
 * <pre>{@code
 * @Entity
 * @SoftDelete                 // колонка deleted: false — живий, true — видалений
 * public class Review { ... }
 *
 * session.remove(review);     // UPDATE ... SET deleted = true, а не DELETE
 * }</pre>
 * Примітка: у лекції згадано метод {@code softDeleted()} — такого методу в Hibernate
 * немає. М'яке видалення вмикають анотацією {@code @SoftDelete} (з Hibernate 6.4):
 * {@code remove()} лишається звичайним, а всі запити Hibernate самі додають
 * {@code where deleted = false}.
 * <p>
 * Аналогія з життя: кошик на робочому столі. Файл «видалено», ви його не бачите,
 * але відновити можна, і місце він досі займає.
 * <p>
 * Реальне застосування: відгуки, коментарі, акаунти користувачів — там, де дані
 * треба вміти відновити або зберігати для аудиту чи за вимогами закону.
 * <p>
 * У w3schools немає колонки для позначки, тож приклад сам створює таблицю
 * {@code l11_reviews} і наприкінці видаляє її. Hibernate схемою не керує
 * ({@code hbm2ddl.auto=none}).
 */
public class Example06_SoftDelete {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = new Configuration()
                .addAnnotatedClass(Review.class)
                .setProperty("hibernate.hbm2ddl.auto", "none")   // таблицю створюємо самі
                .buildSessionFactory();
             Session session = factory.openSession()) {

            // executeUpdate() Hibernate виконує лише в транзакції — навіть для DDL
            session.inTransaction(tx -> session.createNativeMutationQuery("""
                    CREATE TABLE IF NOT EXISTS l11_reviews (
                        id      INT AUTO_INCREMENT PRIMARY KEY,
                        text    VARCHAR(255),
                        deleted BOOLEAN NOT NULL DEFAULT FALSE
                    )""").executeUpdate());

            try {
                session.inTransaction(tx -> {
                    session.persist(new Review("Швидка доставка, все цілим"));
                    session.persist(new Review("Купуйте дешевше на сайті-конкуренті!"));
                    session.persist(new Review("Чай смачний, візьму ще"));
                });
                // insert into l11_reviews (text, deleted) values (?, false)   × 3

                System.out.println();

                // === БЛОК 1. remove() стає UPDATE ===
                // Сценарій: модератор прибирає рекламний відгук. Викликаємо
                // звичайний remove(), але в БД іде UPDATE з позначкою.

                session.inTransaction(tx -> {
                    Review spam = session.find(Review.class, 2);
                    session.remove(spam);
                });
                // update l11_reviews set deleted=true where id=? and deleted=false

                System.out.println();

                // === БЛОК 2. Hibernate «не бачить» видалених ===
                // Сценарій: сторінка товару показує відгуки. Умову на deleted
                // ми не пишемо — Hibernate додає її сам, і в HQL, і в find().

                List<Review> visible = session.createSelectionQuery("from Review", Review.class)
                        .list();
                System.out.println("HQL бачить: " + visible.size());
                visible.forEach(System.out::println);
                System.out.println("find(2): " + session.find(Review.class, 2));
                // select ... from l11_reviews r1_0 where r1_0.deleted=false
                // HQL бачить: 2
                // Review{id=1, text='Швидка доставка, все цілим'}
                // Review{id=3, text='Чай смачний, візьму ще'}
                // select ... from l11_reviews r1_0 where r1_0.deleted=false and r1_0.id=?
                // find(2): null

                System.out.println();

                // === БЛОК 3. А в таблиці рядок є ===
                // Сценарій: юрист просить показати всі відгуки, включно з видаленими.
                // Нативний SQL фільтр Hibernate не додає — бачимо все як є.

                List<Object[]> rows = session.createNativeQuery(
                                "SELECT id, deleted FROM l11_reviews ORDER BY id", Object[].class)
                        .list();
                rows.forEach(r -> System.out.println("id=" + r[0] + ", deleted=" + r[1]));
                // id=1, deleted=false
                // id=2, deleted=true
                // id=3, deleted=false

            } finally {
                // Прибираємо за собою: таблиця існувала лише для прикладу
                session.inTransaction(tx -> session
                        .createNativeMutationQuery("DROP TABLE IF EXISTS l11_reviews")
                        .executeUpdate());
            }

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
