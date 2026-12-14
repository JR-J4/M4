package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;

import java.util.List;
import java.util.Locale;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>агрегатні функції, {@code group by}, {@code having}</b> у HQL.
 * <p>
 * Функції ті самі, що й у SQL: {@code count()}, {@code sum()}, {@code min()},
 * {@code max()}, {@code avg()}. {@code group by} і {@code having} працюють так само.
 * Типи результатів: {@code count} → {@code Long}, {@code avg} → {@code Double},
 * {@code sum}/{@code min}/{@code max} — тип поля.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * select count(*), avg(p.price) from Product p
 * select o.employee.lastName, count(o) from Order o group by o.employee.lastName having count(o) > 20
 * }</pre>
 * Кілька значень у рядку результату можна отримати як {@code Object[]} або одразу
 * в record: Hibernate викличе його конструктор з колонками в тому самому порядку.
 * <p>
 * Аналогія з життя: каса наприкінці зміни — не список усіх чеків,
 * а «чеків 54, виручка 12 300, середній чек 228».
 * <p>
 * Реальне застосування: дашборди, звіти продажів, KPI менеджерів.
 */
public class Example06_Functions {

    /** Рядок звіту: прізвище менеджера і кількість його замовлень. */
    public record ManagerStat(String lastName, Long orders) {
    }

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. Агрегати по всій таблиці ===
            // Сценарій: директор питає «скільки в нас товарів і яка ціна — мін, макс, середня?»
            // Кілька значень в одному рядку → Object[].

            Object[] stats = session.createQuery("""
                            select count(*), min(p.price), max(p.price), avg(p.price)
                            from Product p""", Object[].class)
                    .uniqueResult();
            System.out.printf(Locale.ROOT, "Товарів: %d, мін: %.2f, макс: %.2f, середня: %.2f%n",
                    stats[0], stats[1], stats[2], stats[3]);
            // Товарів: 77, мін: 2.50, макс: 318.84, середня: 30.02

            System.out.println();

            // === БЛОК 2. group by + having → одразу в record ===
            // Сценарій: KPI — у кого з менеджерів понад 20 замовлень.
            // Групуємо по пов'язаній сутності (o.employee.lastName — неявний join).
            // Результат — List<ManagerStat>: Hibernate сам викличе конструктор record.

            List<ManagerStat> top = session.createQuery("""
                            select o.employee.lastName, count(o)
                            from Order o
                            group by o.employee.lastName
                            having count(o) > 20
                            order by count(o) desc""", ManagerStat.class)
                    .list();
            top.forEach(System.out::println);
            // SQL: select e1_0.LastName, count(o1_0.OrderID) from Orders o1_0
            //      join Employees e1_0 on e1_0.EmployeeID=o1_0.EmployeeID
            //      group by e1_0.LastName having count(o1_0.OrderID)>20 order by count(o1_0.OrderID) desc
            // ManagerStat[lastName=Peacock, orders=40]
            // ManagerStat[lastName=Leverling, orders=31]
            // ManagerStat[lastName=Davolio, orders=29]
            // ManagerStat[lastName=Callahan, orders=27]

            System.out.println();

            // === БЛОК 3. sum() з умовою ===
            // Сценарій: сума цін товарів постачальника 1 — скільки коштує «набір усього по одному».

            Double sum = session.createQuery(
                            "select sum(price) from Product where supplierId = :s", Double.class)
                    .setParameter("s", 1)
                    .uniqueResult();
            System.out.println("Сума цін постачальника 1: " + sum);
            // Сума цін постачальника 1: 57.19

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
