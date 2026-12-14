package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import ua.com.javarush.jsquad.m4.entity.Customer;
import ua.com.javarush.jsquad.m4.entity.Order;

import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>запити з параметрами</b> і захист від SQL-ін'єкцій.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * session.createQuery("from Order where employee.lastName = :name", Order.class)
 *        .setParameter("name", "King");
 *
 * session.createQuery("from Customer where country in (:countries)", Customer.class)
 *        .setParameterList("countries", List.of("Spain", "Italy"));
 * }</pre>
 * Параметр — це «дірка» в запиті, яку заповнюють окремо. Значення ніколи не стає
 * частиною тексту запиту, тож ним неможливо зламати запит.
 * <p>
 * Аналогія з життя: бланк з полями «ПІБ: ____». Хоч що впишіть у поле,
 * текст самого бланка від цього не зміниться.
 * <p>
 * Реальне застосування: будь-який пошук і фільтр, що приходить від користувача:
 * форма входу, рядок пошуку, фільтри в інтернет-магазині.
 */
public class Example04_Parameters {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. Іменований параметр :name ===
            // Сценарій: у CRM є поле «прізвище менеджера». Запит один, а значення різні —
            // тому ім'я не вписуємо в рядок, а передаємо параметром.


            // King: 14 замовлень String[] managers = {"King", "Davolio"};   // імітуємо ввід користувача
            //            for (String lastName : managers) {
            //                List<Order> orders = session.createQuery(
            //                                "from Order where employee.lastName = :lastName", Order.class)
            //                        .setParameter("lastName", lastName)
            //                        .list();
            //                System.out.println(lastName + ": " + orders.size() + " замовлень");
            //            }
            // Davolio: 29 замовлень

            System.out.println();

            // === БЛОК 2. setParameterList() — значення-список для IN ===
            // Сценарій: фільтр «Країна» з кількома галочками. Скільки галочок —
            // невідомо заздалегідь, тому передаємо колекцію (підійде й масив).

            List<String> checked = List.of("Spain", "Italy", "Portugal");
            List<Customer> customers = session.createQuery(
                            "from Customer where country in (:countries) order by country, name", Customer.class)
                    .setParameterList("countries", checked)
                    .list();
            System.out.println("Клієнтів у " + checked + ": " + customers.size());
            customers.stream().limit(3).forEach(System.out::println);
            // SQL: ... where c1_0.Country in (?,?,?) — по знаку ? на кожен елемент списку
            // Клієнтів у [Spain, Italy, Portugal]: 10
            // Customer{id=27, name='Franchi S.p.A.', city='Torino', country='Italy'}
            // Customer{id=49, name='Magazzini Alimentari Riuniti', city='Bergamo', country='Italy'}
            // Customer{id=66, name='Reggiani Caseifici', city='Reggio Emilia', country='Italy'}

            System.out.println();

            // === БЛОК 3. SQL-ін'єкція: ТАК РОБИТИ НЕ МОЖНА ===
            // Сценарій: «хакер» вводить у поле пошуку не назву клієнта, а шматок HQL.
            // Якщо склеїти рядок, умова or '1'='1' завжди істинна — і запит
            // поверне ВСІХ клієнтів замість жодного.

            String userInput = "x' or '1'='1";

            // ❌ ТАК РОБИТИ НЕ МОЖНА — склеювання рядків
            String badHql = "from Customer where name = '" + userInput + "'";
            System.out.println("Склеєний HQL: " + badHql);
            List<Customer> leaked = session.createQuery(badHql, Customer.class).list();
            System.out.println("❌ Склеювання повернуло клієнтів: " + leaked.size());
            // Склеєний HQL: from Customer where name = 'x' or '1'='1'
            // ❌ Склеювання повернуло клієнтів: 93   ← усю таблицю!

            // ✅ Правильно — параметр. Увесь рядок вважається назвою клієнта.
            List<Customer> safe = session.createQuery(
                            "from Customer where name = :name", Customer.class)
                    .setParameter("name", userInput)
                    .list();
            System.out.println("✅ Параметр повернув клієнтів: " + safe.size());
            // ✅ Параметр повернув клієнтів: 0     ← клієнта з такою дивною назвою немає

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
