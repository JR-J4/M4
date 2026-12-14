package ua.com.javarush.jsquad.m4;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import ua.com.javarush.jsquad.m4.entity.Employee;

import java.time.LocalDate;
import java.util.List;

/**
 * Лекція #10 «HQL, Запити до бази даних».
 * <p>
 * Тема: <b>іменовані запити (NamedQuery)</b>.
 * <p>
 * Запит не пишуть у коді, а описують анотацією над Entity, даючи йому ім'я.
 * Потім беруть за іменем. Оголошення — у класі {@link Employee}:
 * <pre>{@code
 * @NamedQuery(name = "Employee_FindById", query = "from Employee where id = :id")
 * }</pre>
 * Виклик:
 * <pre>{@code
 * session.createNamedQuery("Employee_FindById", Employee.class).setParameter("id", 5)
 * }</pre>
 * Примітка: у лекції — {@code @org.hibernate.annotations.NamedQueries({...})}.
 * Зараз пишуть стандартну {@code @jakarta.persistence.NamedQuery}; вона повторювана,
 * тож обгортка {@code @NamedQueries} не потрібна — анотацій ставлять кілька поспіль.
 * Додаткові налаштування ({@code timeout}, {@code fetchSize}, {@code cacheable})
 * має {@code @org.hibernate.annotations.NamedQuery}, або їх задають через {@code hints}.
 * <p>
 * Перевага: Hibernate перевіряє синтаксис усіх NamedQuery ще під час створення
 * {@code SessionFactory}. Помилка в запиті «вистрілить» при старті програми,
 * а не через тиждень, коли хтось натисне рідкісну кнопку.
 * <p>
 * Аналогія з життя: швидкий набір у телефоні — номер записали один раз
 * під іменем «Мама», далі просто тиснете на ім'я.
 * <p>
 * Реальне застосування: часто вживані запити сутності («знайти за email»,
 * «активні користувачі») тримають поруч з Entity, щоб не розкидати HQL по коду.
 */
public class Example07_NamedQueries {

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        try (SessionFactory factory = HibernateUtil.newSessionFactory();
             Session session = factory.openSession()) {

            // === БЛОК 1. Запит з параметром за іменем ===
            // Сценарій: картка співробітника в HR-системі.

            Employee employee = session.createNamedQuery("Employee_FindById", Employee.class)
                    .setParameter("id", 5)
                    .uniqueResult();
            System.out.println("Employee_FindById(5): " + employee);
            // Employee_FindById(5): Employee{id=5, Steven Buchanan, birthDate=1955-03-04}

            System.out.println();

            // === БЛОК 2. Запит без параметрів ===
            // Сценарій: довідник співробітників за алфавітом.

            List<Employee> all = session.createNamedQuery("Employee_FindAll", Employee.class)
                    .setMaxResults(3)    // пагінація працює так само, як і для звичайного запиту
                    .list();
            System.out.println("Employee_FindAll (перші 3):");
            all.forEach(e -> System.out.println("  " + e));
            //   Employee{id=5, Steven Buchanan, birthDate=1955-03-04}
            //   Employee{id=8, Laura Callahan, birthDate=1958-01-09}
            //   Employee{id=1, Nancy Davolio, birthDate=1968-12-08}

            System.out.println();

            // === БЛОК 3. Той самий запит — різні параметри ===
            // Сценарій: HR шукає співробітників, народжених після певного року.

            for (int year : new int[]{1960, 1965}) {
                List<Employee> young = session.createNamedQuery("Employee_FindBornAfter", Employee.class)
                        .setParameter("date", LocalDate.of(year, 1, 1))
                        .list();
                System.out.println("Народжені після " + year + ": " + young.size());
            }
            // Народжені після 1960: 5
            // Народжені після 1965: 2

        } catch (Exception e) {
            HibernateUtil.explain(e);
        }
    }
}
