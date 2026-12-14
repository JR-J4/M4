package ua.com.javarush.jsquad.m4;

import jakarta.persistence.PersistenceException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import ua.com.javarush.jsquad.m4.entity.Order;
import ua.com.javarush.jsquad.m4.entity.OrderDetail;

/**
 * Лекція #11 «Hibernate: стан об'єкта, save, update, delete».
 * <p>
 * Тема: <b>каскадне видалення і видалення сиріт (orphan removal)</b>.
 * <pre>{@code
 * @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
 * private List<OrderDetail> details;
 *
 * session.remove(order);           // каскад: спершу DELETE рядків, потім замовлення
 * order.getDetails().remove(d);    // orphan: рядок без батька → DELETE
 * }</pre>
 * У SQL (рівень 3) те саме робить {@code FOREIGN KEY ... ON DELETE CASCADE} —
 * на рівні БД. У w3schools його немає, тому без каскаду в Hibernate видалити
 * замовлення з рядками не вийде: зовнішній ключ {@code OrderDetails.OrderID} не дасть.
 * <p>
 * Аналогія з життя: каскад — знесли будинок, разом з ним зникли й квартири.
 * Сирота — квартиру викреслили з плану будинку, будинок стоїть, а квартири вже немає.
 * <p>
 * Реальне застосування: замовлення і його рядки, пост і коментарі, кошик
 * і товари в ньому — дочірні записи без батька не потрібні.
 * <p>
 * Приклад змінює {@code Orders} і {@code OrderDetails}, але наприкінці робить
 * {@code rollback()}.
 */
public class Example05_CascadeOrphan {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            Transaction transaction = session.beginTransaction();
            try {
                Order order = session.find(Order.class, 10248);
                System.out.println(order + ", рядків: " + order.getDetails().size());
                // select ... from Orders o1_0 where o1_0.OrderID=?
                // select ... from OrderDetails d1_0 where d1_0.OrderID=?   ← LAZY-список, при size()
                // Order{id=10248, orderDate=1996-07-04}, рядків: 3

                System.out.println();

                // === БЛОК 1. Orphan removal — прибрали рядок зі списку ===
                // Сценарій: клієнт видалив один товар із замовлення. Ми лише
                // прибираємо елемент з Java-списку — Hibernate сам видалить рядок з БД.

                OrderDetail removedLine = order.getDetails().remove(0);
                session.flush();
                System.out.println("Прибрали " + removedLine + ", лишилось: " + order.getDetails().size());
                // delete from OrderDetails where OrderDetailID=?
                // Прибрали OrderDetail{id=1, productId=11, quantity=12}, лишилось: 2

                System.out.println();

                // === БЛОК 2. Каскадне видалення — видалили батька ===
                // Сценарій: замовлення скасовано повністю. Викликаємо remove()
                // лише для Order — Hibernate спершу видалить усі його рядки,
                // інакше MySQL не дав би видалити замовлення через FOREIGN KEY.

                session.remove(order);
                session.flush();
                System.out.println("Замовлення 10248 після remove(): "
                        + session.find(Order.class, 10248));
                // delete from OrderDetails where OrderDetailID=?   ← рядок 2
                // delete from OrderDetails where OrderDetailID=?   ← рядок 3
                // delete from Orders where OrderID=?
                // select ... from Orders o1_0 where o1_0.OrderID=?
                // Замовлення 10248 після remove(): null

            } finally {
                transaction.rollback();   // навчальний приклад — нічого не зберігаємо
            }

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }
}
