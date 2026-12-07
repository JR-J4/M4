package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate».
 * <p>
 * Тема: <b>базові операції</b> — отримати, додати, видалити об'єкт — і транзакції.
 * <p>
 * Транзакція — група дій, які виконуються або всі разом, або жодна.
 * Читати можна без явної транзакції, а все, що змінює дані
 * ({@code INSERT}, {@code UPDATE}, {@code DELETE}), — тільки в транзакції.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * Shipper s = session.find(Shipper.class, 1);   // SELECT
 *
 * Transaction tx = session.beginTransaction();
 * session.persist(shipper);                     // INSERT
 * session.remove(shipper);                      // DELETE
 * tx.commit();                                  // або tx.rollback()
 * }</pre>
 * Примітка: у лекції згадано {@code session.save()} і {@code session.get()} — це
 * старе Hibernate API, у Hibernate 7 воно видалене або застаріле. Використовуємо
 * методи стандарту JPA: {@code persist()}, {@code find()}, {@code remove()}
 * (оновлення — {@code merge()}, детально — у лекції 11).
 * <p>
 * Аналогія з життя: кошик в інтернет-магазині. Додаєте й прибираєте товари
 * ({@code persist}/{@code remove}), а гроші списуються лише після кнопки
 * «Оплатити» ({@code commit}). Закрили вкладку — нічого не сталося ({@code rollback}).
 * <p>
 * Реальне застосування: реєстрація користувача ({@code persist}), картка
 * замовлення ({@code find}), видалення акаунта ({@code remove}).
 * <p>
 * Приклад змінює таблицю {@code Shippers}, але всі зміни відкочуються
 * {@code rollback()} — у w3schools нічого не лишається.
 */
public class Example04_Crud {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = new Configuration()
                .addAnnotatedClass(Shipper.class)
                .buildSessionFactory();
             Session session = factory.openSession()) {

            Transaction transaction = session.beginTransaction();

            try {
                // === БЛОК 1. persist() — додаємо нову службу доставки ===
                // Сценарій: магазин підписав договір з «Новою поштою». Створюємо
                // звичайний Java-об'єкт — id у нього ще немає. persist() виконує
                // INSERT, MySQL генерує ShipperID (AUTO_INCREMENT), і Hibernate
                // записує його прямо в наш об'єкт.

                Shipper novaPoshta = new Shipper("Nova Poshta", "+380 800 500 609");
                System.out.println("До persist():    " + novaPoshta);

                session.persist(novaPoshta);

                System.out.println("Після persist(): " + novaPoshta);
                // До persist():    Shipper{id=null, name='Nova Poshta', phone='+380 800 500 609'}
                // Hibernate:
                //     insert
                //     into
                //         Shippers
                //         (ShipperName, phone)
                //     values
                //         (?, ?)
                // Після persist(): Shipper{id=4, name='Nova Poshta', phone='+380 800 500 609'}
                //   ↑ id прийшов з БД: Hibernate виконав INSERT одразу, щоб дізнатися ключ.
                //     id=4 — на свіжій БД. rollback() не повертає лічильник AUTO_INCREMENT,
                //     тож при наступних запусках буде 5, 6, ... — це нормально для MySQL

                System.out.println();

                // === БЛОК 2. find() — читаємо за ключем ===
                // Сценарій: менеджер відкриває картку щойно доданої служби.
                // Зверніть увагу: SELECT у консолі НЕМАЄ. Сесія пам'ятає об'єкти,
                // з якими працює (кеш першого рівня), і повертає той самий об'єкт.

                Shipper found = session.find(Shipper.class, novaPoshta.getId());

                System.out.println("find(): " + found);
                System.out.println("Той самий об'єкт? " + (found == novaPoshta));
                // find(): Shipper{id=4, name='Nova Poshta', phone='+380 800 500 609'}
                // Той самий об'єкт? true

                System.out.println();

                // === БЛОК 3. remove() — видаляємо ===
                // Сценарій: договір розірвали — службу треба прибрати зі списку.
                // remove() приймає об'єкт (не id!), тож спочатку його знаходять.
                // DELETE піде в БД перед commit() або перед наступним запитом —
                // flush() викликаємо вручну, щоб побачити SQL саме тут.

                session.remove(found);
                session.flush();

                System.out.println("Після remove(): " + session.find(Shipper.class, novaPoshta.getId()));
                // Hibernate:
                //     delete
                //     from
                //         Shippers
                //     where
                //         ShipperID=?
                // Hibernate:
                //     select ... from Shippers s1_0 where s1_0.ShipperID=?
                //   ↑ тепер SELECT є: об'єкт видалено із сесії, Hibernate іде в БД
                // Після remove(): null

            } finally {
                // === БЛОК 4. rollback() — скасовуємо все ===
                // Сценарій: це навчальний приклад, тож нічого не зберігаємо.
                // У реальному коді тут був би transaction.commit().
                transaction.rollback();
            }

            System.out.println();

            long count = session
                    .createSelectionQuery("select count(*) from Shipper", Long.class)
                    .getSingleResult();
            System.out.println("Після rollback() служб доставки: " + count);
            // Після rollback() служб доставки: 3

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
