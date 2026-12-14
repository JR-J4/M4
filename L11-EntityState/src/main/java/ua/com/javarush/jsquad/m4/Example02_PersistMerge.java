package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>як зберегти і змінити об'єкт</b> — {@code persist()} і {@code merge()}.
 * <pre>{@code
 * session.persist(newObj);                 // Transient → Persistent, INSERT
 * Shipper managed = session.merge(obj);    // Detached → копія Persistent, UPDATE
 *                                          // (Transient без id → INSERT)
 * }</pre>
 * {@code merge()} не «приєднує» переданий об'єкт, а повертає <b>інший</b> —
 * керований сесією. Працювати далі треба з результатом.
 * <p>
 * Примітка: у лекції ще є {@code save()}, {@code update()} і {@code saveOrUpdate()}.
 * У Hibernate 7 їх видалено з {@code Session}. Заміна:
 * <pre>
 * save()          → persist()   (id після нього вже в об'єкті: obj.getId())
 * update()        → merge()
 * saveOrUpdate()  → merge()     (немає id → INSERT, є id → UPDATE)
 * </pre>
 * Аналогія з життя: {@code merge()} — як здати заповнений паперовий бланк у
 * банк. Працівник переносить дані у свою картку в системі (копію), а ваш бланк
 * лишається у вас і далі ні на що не впливає.
 * <p>
 * Реальне застосування: форма редагування на сайті. Об'єкт прочитали в одному
 * запиті (сесія закрилася — Detached), користувач змінив поля, і в наступному
 * запиті {@code merge()} записує зміни.
 * <p>
 * Приклад змінює {@code Shippers}, але наприкінці робить {@code rollback()}.
 */
public class Example02_PersistMerge {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory()) {

            // Перша сесія лише читає службу №1 і закривається — об'єкт стає DETACHED.
            // Так поводиться будь-який веб-застосунок: прочитали → віддали у форму.
            Shipper detached;
            try (Session readSession = factory.openSession()) {
                detached = readSession.find(Shipper.class, 1);
            }
            detached.setPhone("(503) 555-0000");   // користувач змінив телефон у формі

            try (Session session = factory.openSession()) {
                Transaction transaction = session.beginTransaction();
                try {
                    // === БЛОК 1. persist() — новий об'єкт ===
                    // Сценарій: додаємо нову службу доставки. INSERT виконується
                    // одразу, бо MySQL має видати id (AUTO_INCREMENT). Для інших
                    // стратегій id Hibernate відклав би INSERT до flush()/commit().

                    Shipper meest = new Shipper("Meest", "0 800 503 000");
                    session.persist(meest);
                    System.out.println("persist(): id=" + meest.getId());
                    // insert into Shippers (ShipperName, phone) values (?, ?)
                    // persist(): id=4
                    //   ↑ id на свіжій БД; rollback не повертає AUTO_INCREMENT, тож далі буде більше

                    System.out.println();

                    // === БЛОК 2. merge() Detached-об'єкта — UPDATE ===
                    // Сценарій: користувач натиснув «Зберегти» у формі редагування.
                    // Hibernate спершу читає рядок (SELECT), копіює в нього поля
                    // з переданого об'єкта, а UPDATE виконає під час flush().

                    Shipper managed = session.merge(detached);
                    session.flush();
                    System.out.println("merge(): той самий об'єкт? " + (managed == detached));
                    System.out.println("detached у сесії? " + session.contains(detached)
                            + ", managed у сесії? " + session.contains(managed));
                    // select ... from Shippers s1_0 where s1_0.ShipperID=?
                    // update Shippers set ShipperName=?, phone=? where ShipperID=?
                    // merge(): той самий об'єкт? false
                    // detached у сесії? false, managed у сесії? true

                    System.out.println();

                    // === БЛОК 3. merge() нового об'єкта — INSERT ===
                    // Сценарій: та сама форма, але «Створити»: id ще немає.
                    // merge() сам здогадується, що потрібен INSERT (як колись saveOrUpdate()).

                    Shipper draft = new Shipper("Delivery", "0 800 505 911");
                    Shipper saved = session.merge(draft);
                    System.out.println("merge() без id: draft.id=" + draft.getId()
                            + ", saved.id=" + saved.getId());
                    // insert into Shippers (ShipperName, phone) values (?, ?)
                    // merge() без id: draft.id=null, saved.id=5
                    //   ↑ id отримала лише копія; переданий об'єкт не змінився

                    System.out.println();

                    // === БЛОК 4. merge() Persistent-об'єкта — нічого не робить ===
                    // Сценарій: зайвий виклик «про всяк випадок». Об'єкт уже в сесії,
                    // його зміни і так запишуться — merge() просто поверне його ж.

                    System.out.println("merge(managed) == managed? " + (session.merge(managed) == managed));
                    // merge(managed) == managed? true   (жодного SQL)

                } finally {
                    transaction.rollback();   // навчальний приклад — нічого не зберігаємо
                }
            }

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
