package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.query.Query;
import ua.com.javarush.jsquad.m4.entity.Customer;
import ua.com.javarush.jsquad.m4.entity.Product;

import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>знайомство з HQL</b> і класом {@code Query}.
 * <p>
 * HQL (Hibernate Query Language) — це SQL, перероблений під об'єкти. Відмінності:
 * <ol>
 *     <li>замість імені таблиці — ім'я <b>класу</b> ({@code Product}, а не {@code Products});</li>
 *     <li>замість імені колонки — ім'я <b>поля</b> ({@code name}, а не {@code ProductName});</li>
 *     <li>{@code select} можна не писати, якщо потрібні цілі об'єкти.</li>
 * </ol>
 * Решта — як у SQL: {@code WHERE}, {@code ORDER BY}, {@code GROUP BY}, {@code HAVING}.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * Query<Product> query = session.createQuery("from Product where price > 50", Product.class);
 * List<Product> list = query.list();            // JPA-синонім: getResultList()
 * Product one = query.uniqueResult();           // JPA-синонім: getSingleResult()
 * }</pre>
 * Примітка: у лекції запит створюється й без типу ({@code createQuery("from User")}).
 * Такий метод застарів — зараз завжди передають клас результату другим аргументом.
 * <p>
 * Аналогія з життя: SQL — це адреса «вулиця Products, будинок 7, квартира ProductName»,
 * HQL — «товар №7, його назва». Ви говорите про предмети, а Hibernate сам знає адресу.
 * <p>
 * Реальне застосування: майже всі запити «знайти за умовою» в Hibernate-проєктах
 * пишуть на HQL — він не прив'язаний до конкретної СУБД.
 */
public class Example01_HqlBasics {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. from Product — найкоротший HQL-запит ===
            // Сценарій: вітрина магазину показує дорогі товари. Пишемо лише from —
            // select не потрібен, бо хочемо цілі об'єкти Product.
            // Зверніть увагу: price — це поле класу, а в SQL Hibernate підставить колонку Price.

            Query<Product> query = session.createQuery(
                    "from Product where price > 50 order by price desc", Product.class);
            List<Product> expensive = query.list();
            expensive.forEach(System.out::println);
            // Hibernate:
            //     select p1_0.ProductID, p1_0.CategoryID, p1_0.ProductName, p1_0.Price, ...
            //     from Products p1_0
            //     where p1_0.Price>50
            //     order by p1_0.Price desc
            // Product{id=38, name='Côte de Blaye', price=318.84}
            // Product{id=29, name='Thüringer Rostbratwurst', price=123.79}
            // Product{id=9, name='Mishi Kobe Niku', price=92.15}
            // ... (усього 8 товарів)

            System.out.println();

            // === БЛОК 2. select поля — коли результат не того типу, що у from ===
            // Сценарій: для автодоповнення в пошуку потрібні лише назви товарів, а не
            // цілі об'єкти. Тип результату — String, тому другий аргумент String.class.

            List<String> names = session.createQuery(
                            "select name from Product where name like 'Ch%'", String.class)
                    .getResultList();  // те саме, що list(), але з JPA
            System.out.println("Товари на «Ch»: " + names);
            // SQL: select p1_0.ProductName from Products p1_0 where p1_0.ProductName like 'Ch%'
            // Товари на «Ch»: [Chais, Chang, Chef Anton's Cajun Seasoning, Chef Anton's Gumbo Mix,
            //                  Chartreuse verte, Chocolade]

            System.out.println();

            // === БЛОК 3. select distinct і аліаси ===
            // Сценарій: маркетолог хоче список країн, де є клієнти. Країни повторюються,
            // тому distinct. Аліас c працює так само, як у SQL.

            List<String> countries = session.createQuery("""
                            select distinct c.country
                            from Customer c
                            where c.country like 'S%'
                            order by c.country""", String.class)
                    .list();
            System.out.println("Країни на «S»: " + countries);
            // Країни на «S»: [Spain, Sweden, Switzerland]

            System.out.println();

            // === БЛОК 4. uniqueResult() — коли рядок рівно один ===
            // Сценарій: картка клієнта за назвою. Результат — один об'єкт, тож
            // замість list().get(0) беремо uniqueResult(). Якщо рядків буде два —
            // Hibernate кине виняток, а не мовчки візьме перший.

            Customer customer = session.createQuery(
                            "from Customer where name = 'Alfreds Futterkiste'", Customer.class)
                    .uniqueResult();   // JPA-синонім: getSingleResult()
            System.out.println("Знайдено: " + customer);
            // Знайдено: Customer{id=1, name='Alfreds Futterkiste', city='Hamburg', country='Germany'}

            // uniqueResult() на порожньому результаті повертає null,
            // а getSingleResult() кидає NoResultException — різниця, яку варто пам'ятати
            Customer nobody = session.createQuery(
                            "from Customer where name = 'Немає такого'", Customer.class)
                    .uniqueResult();
            System.out.println("Неіснуючий клієнт: " + nobody);
            // Неіснуючий клієнт: null

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
