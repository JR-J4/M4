package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>видалення</b> — через {@code remove()}, HQL і нативний SQL.
 * <pre>{@code
 * session.remove(obj);                                   // DELETE під час flush()/commit()
 *
 * session.createMutationQuery("delete from Shipper where id = :id")
 *        .setParameter("id", id).executeUpdate();         // DELETE одразу, повз сесію
 *
 * session.createNativeMutationQuery("DELETE FROM Shippers WHERE ShipperID = :id")
 *        .setParameter("id", id).executeUpdate();         // те саме, але на SQL
 * }</pre>
 * Різниця: {@code remove()} працює з об'єктом і сесія знає про видалення.
 * HQL/SQL-запити йдуть прямо в БД — Java-об'єкти, які вже є в сесії, про це
 * <b>не дізнаються</b>.
 * <p>
 * Примітка: у лекції — {@code session.delete()}; у Hibernate 7 його видалено,
 * замість нього — {@code remove()}. Для запитів, що змінюють дані, є окремі
 * {@code createMutationQuery()} / {@code createNativeMutationQuery()}.
 * <p>
 * Аналогія з життя: {@code remove()} — попросити секретаря викреслити клієнта:
 * він оновить і журнал, і свої нотатки. HQL/SQL-delete — самому стерти рядок
 * у журналі: секретар далі пам'ятає клієнта, бо його нотатки ніхто не оновив.
 * <p>
 * Реальне застосування: {@code remove()} — видалити один запис, з яким уже
 * працюєте. HQL-delete — масове видалення: «усі прострочені токени», «кошики
 * старші за 30 днів» — без завантаження тисяч об'єктів у пам'ять.
 * <p>
 * Приклад змінює {@code Shippers}, але наприкінці робить {@code rollback()}.
 */
public class Example04_Remove {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            Transaction transaction = session.beginTransaction();
            try {
                // Три тестові служби, щоб було що видаляти
                Shipper first = new Shipper("Courier A", "111");
                Shipper second = new Shipper("Courier B", "222");
                Shipper third = new Shipper("Courier C", "333");
                session.persist(first);
                session.persist(second);
                session.persist(third);

                // === БЛОК 1. remove() — видалення через об'єкт ===
                // Сценарій: договір з «Courier A» розірвано. remove() лише планує
                // DELETE; у БД він піде на flush() або commit().

                session.remove(first);
                System.out.println("remove() викликано, SQL ще не було");
                session.flush();
                System.out.println("find() після flush(): " + session.find(Shipper.class, first.getId()));
                // remove() викликано, SQL ще не було
                // delete from Shippers where ShipperID=?
                // find() після flush(): null

                System.out.println();

                // === БЛОК 2. HQL delete — повз сесію ===
                // Сценарій: адмінка видаляє службу за id. executeUpdate() виконує
                // DELETE одразу й повертає кількість рядків. Але об'єкт second
                // досі в сесії — вона не знає, що рядка вже немає.

                int deleted = session.createMutationQuery("delete from Shipper where id = :id")
                        .setParameter("id", second.getId())
                        .executeUpdate();
                System.out.println("HQL: видалено рядків = " + deleted);
                System.out.println("Сесія досі тримає: " + session.find(Shipper.class, second.getId()));
                // delete s1_0 from Shippers s1_0 where s1_0.ShipperID=?
                // HQL: видалено рядків = 1
                // Сесія досі тримає: Shipper{id=5, name='Courier B', phone='222'}
                //   ↑ SELECT не було: find() узяв «мертвий» об'єкт з кешу сесії
                //     (id=5 — на свіжій БД)

                System.out.println();

                // === БЛОК 3. NativeQuery — те саме на SQL ===
                // Сценарій: масове прибирання тестових записів чистим SQL.
                // Тут використовуємо імена таблиці й колонок, а не класу й полів.

                int nativeDeleted = session.createNativeMutationQuery(
                                "DELETE FROM Shippers WHERE ShipperName LIKE :prefix")
                        .setParameter("prefix", "Courier%")
                        .executeUpdate();
                System.out.println("SQL: видалено рядків = " + nativeDeleted);
                // DELETE FROM Shippers WHERE ShipperName LIKE ?
                // SQL: видалено рядків = 1   (лишався тільки Courier C)

            } finally {
                transaction.rollback();   // навчальний приклад — нічого не зберігаємо
            }

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
