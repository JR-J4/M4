package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Shipper;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>як отримати об'єкт за id</b> — {@code find()}, {@code getReference()},
 * а також {@code refresh()}.
 * <pre>{@code
 * Shipper s = session.find(Shipper.class, 1);          // SELECT одразу; немає → null
 * Shipper p = session.getReference(Shipper.class, 1);  // proxy, SELECT — при першому get...()
 * session.refresh(s);                                  // перечитати поля з БД
 * }</pre>
 * Примітка: у лекції — {@code get()} і {@code load()}. У Hibernate 7 {@code load(Class, id)}
 * видалено (заміна — {@code getReference()}), а {@code get()} застарів: він робить
 * те саме, що {@code find()}, тож використовуємо стандартний JPA-метод {@code find()}.
 * <p>
 * Аналогія з життя: {@code find()} — взяти книжку з полиці в руки.
 * {@code getReference()} — отримати картку з номером книжки: по книжку підуть,
 * лише коли захочете її прочитати. А якщо такої книжки немає — дізнаєтесь
 * тільки тоді.
 * <p>
 * Реальне застосування: {@code find()} — сторінка «картка товару».
 * {@code getReference()} — коли потрібен лише зв'язок за id, без даних
 * ({@code order.setShipper(session.getReference(Shipper.class, 3))}).
 * {@code refresh()} — коли рядок змінили тригер, процедура чи інша програма.
 */
public class Example03_FindReferenceRefresh {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory()) {

            // === БЛОК 1. find() — справжній об'єкт або null ===
            // Сценарій: користувач відкрив /shippers/1 і /shippers/999.
            // Для неіснуючого id find() не кидає виняток, а повертає null — зручно для 404.

            try (Session session = factory.openSession()) {
                System.out.println("find(1):   " + session.find(Shipper.class, 1));
                System.out.println("find(999): " + session.find(Shipper.class, 999));
            }
            // select ... from Shippers s1_0 where s1_0.ShipperID=?
            // find(1):   Shipper{id=1, name='Speedy Express', phone='(503) 555-9831'}
            // select ... from Shippers s1_0 where s1_0.ShipperID=?
            // find(999): null

            System.out.println();

            // === БЛОК 2. getReference() — proxy без SELECT ===
            // Сценарій: потрібен лише «вказівник» на службу №2. Hibernate повертає
            // proxy — підклас Shipper, всередині якого поки тільки id.
            // getId() SELECT не викликає, getName() — викликає.

            try (Session session = factory.openSession()) {
                Shipper proxy = session.getReference(Shipper.class, 2);
                System.out.println("Клас:  " + proxy.getClass().getSimpleName());
                System.out.println("id:    " + proxy.getId());
                System.out.println("name:  " + proxy.getName());
            }
            // Клас:  Shipper$HibernateProxy
            // id:    2
            // select ... from Shippers s1_0 where s1_0.ShipperID=?
            // name:  United Package
            //   ↑ SELECT з'явився лише перед getName()

            System.out.println();

            // === БЛОК 3. Proxy неіснуючого рядка і proxy після закриття сесії ===
            // Сценарій: дві типові пастки. Про неіснуючий id getReference() не
            // скаже — виняток буде при першому зверненні. А proxy, який так і не
            // завантажився до закриття сесії (Detached), завантажитись уже не зможе.

            try (Session session = factory.openSession()) {
                Shipper ghost = session.getReference(Shipper.class, 999);
                ghost.getName();
            } catch (PersistenceException e) {
                System.out.println("id=999: " + e.getClass().getSimpleName());
            }
            // select ... from Shippers s1_0 where s1_0.ShipperID=?
            // id=999: ObjectNotFoundException

            Shipper detachedProxy;
            try (Session session = factory.openSession()) {
                detachedProxy = session.getReference(Shipper.class, 3);
            }
            try {
                detachedProxy.getName();
            } catch (RuntimeException e) {
                System.out.println("Після close(): " + e.getClass().getSimpleName());
            }
            // Після close(): LazyInitializationException

            System.out.println();

            // === БЛОК 4. refresh() — перечитати об'єкт з БД ===
            // Сценарій: телефон служби №3 змінила інша програма (імітуємо
            // нативним UPDATE в обхід сесії). Об'єкт у пам'яті про це не знає,
            // а refresh() підтягує актуальні дані — це persist() «навпаки».

            try (Session session = factory.openSession()) {
                Transaction transaction = session.beginTransaction();
                try {
                    Shipper federal = session.find(Shipper.class, 3);

                    session.createNativeMutationQuery(
                                    "UPDATE Shippers SET Phone = :phone WHERE ShipperID = :id")
                            .setParameter("phone", "(503) 555-1111")
                            .setParameter("id", 3)
                            .executeUpdate();
                    System.out.println("До refresh():    " + federal.getPhone());
                    //   ↑ у БД телефон уже новий, а об'єкт у пам'яті — старий

                    session.refresh(federal);
                    System.out.println("Після refresh(): " + federal.getPhone());
                } finally {
                    transaction.rollback();
                }
            }
            // До refresh():    (503) 555-9931
            // select ... from Shippers s1_0 where s1_0.ShipperID=?
            // Після refresh(): (503) 555-1111

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
