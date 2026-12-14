package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>чотири стани Entity-об'єкта</b>.
 * <pre>
 *              persist()                  detach() / close()
 *  TRANSIENT ───────────► PERSISTENT ─────────────────────► DETACHED
 *  (new, без id)          (сесія стежить)  ◄───────────────  (id є, сесія — ні)
 *                              │                merge()
 *                     remove() ▼
 *                           REMOVED  (рядок буде видалено, Java-об'єкт живий)
 * </pre>
 * Перевірити стан можна так: {@code session.contains(obj)} — чи стежить сесія за об'єктом.
 * <p>
 * Головна фішка стану PERSISTENT — <b>dirty checking</b>: змінили поле через сетер,
 * і Hibernate сам виконає {@code UPDATE} під час {@code flush()}/{@code commit()}.
 * Метод «зберегти зміни» викликати не треба.
 * <p>
 * Аналогія з життя: гість у готелі. Прийшов з вулиці — Transient (готель про нього
 * не знає). Зареєструвався — Persistent (адміністратор бачить кожну зміну номера).
 * Виїхав — Detached (картка в базі лишилась, але за ним уже не стежать).
 * Анулював бронь — Removed (картку видалять, хоча сама людина нікуди не зникла).
 * <p>
 * Реальне застосування: розуміння станів пояснює «загадкові» баги — чому зміни
 * не зберіглися (об'єкт був Detached) або зберіглися без виклику методу (Persistent).
 * <p>
 * Приклад змінює {@code Shippers}, але наприкінці робить {@code rollback()}.
 */
public class Example01_EntityStates {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            Transaction transaction = session.beginTransaction();
            try {
                // === БЛОК 1. TRANSIENT — звичайний Java-об'єкт ===
                // Сценарій: менеджер заповнює форму нової служби доставки,
                // але ще не натиснув «Зберегти». Hibernate про об'єкт не знає.

                Shipper ukrposhta = new Shipper("Ukrposhta", "0 800 300 545");
                System.out.println("TRANSIENT:  id=" + ukrposhta.getId()
                        + ", contains=" + session.contains(ukrposhta));
                // TRANSIENT:  id=null, contains=false

                System.out.println();

                // === БЛОК 2. PERSISTENT — сесія стежить за об'єктом ===
                // Сценарій: натиснули «Зберегти» — persist(). Потім менеджер виправив
                // телефон. Ми НЕ викликаємо жодного методу, але після flush()
                // у консолі з'являється UPDATE — це dirty checking.

                session.persist(ukrposhta);
                System.out.println("PERSISTENT: id=" + ukrposhta.getId()
                        + ", contains=" + session.contains(ukrposhta));
                // insert into Shippers (ShipperName, phone) values (?, ?)
                // PERSISTENT: id=4, contains=true
                //   ↑ на свіжій БД id=4; rollback не повертає AUTO_INCREMENT, тож далі буде 5, 6...

                ukrposhta.setPhone("0 800 300 000");
                session.flush();
                // update Shippers set ShipperName=?, phone=? where ShipperID=?

                System.out.println();

                // === БЛОК 3. DETACHED — сесія забула про об'єкт ===
                // Сценарій: об'єкт віддали у веб-форму, сесія вже закрита (тут —
                // detach(), щоб не відкривати другу сесію). Зміни після цього
                // в БД НЕ потрапляють: flush() нічого не виконує.

                session.detach(ukrposhta);
                ukrposhta.setName("Ukrposhta Express");
                session.flush();
                System.out.println("DETACHED:   id=" + ukrposhta.getId()
                        + ", contains=" + session.contains(ukrposhta));
                // DETACHED:   id=4, contains=false
                //   ↑ id є, рядок у БД є, але UPDATE не було — зміну імені загублено.
                //     Повернути об'єкт у сесію — merge() (приклад 02)

                System.out.println();

                // === БЛОК 4. REMOVED — рядок видалено, а об'єкт живий ===
                // Сценарій: службу видалили. Java-об'єкт нікуди не зник —
                // його поля можна читати, але сесія за ним більше не стежить.

                Shipper fromDb = session.find(Shipper.class, ukrposhta.getId());
                session.remove(fromDb);
                session.flush();
                System.out.println("REMOVED:    " + fromDb
                        + ", contains=" + session.contains(fromDb));
                // select ... from Shippers s1_0 where s1_0.ShipperID=?
                // delete from Shippers where ShipperID=?
                // REMOVED:    Shipper{id=4, name='Ukrposhta', phone='0 800 300 000'}, contains=false
                //   ↑ name='Ukrposhta' — у БД так і не потрапило «Express» з блоку 3

            } finally {
                transaction.rollback();   // навчальний приклад — нічого не зберігаємо
            }

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
