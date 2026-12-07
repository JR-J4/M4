package ua.com.javarush.jsquad.m4;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Table;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;

import java.util.List;

/**
 * Лекція #9 «ORM анотації, Entity, Hibernate».
 * <p>
 * Тема: <b>hibernate.hbm2ddl.auto</b> — Hibernate сам створює і змінює таблиці за анотаціями.
 * <p>
 * <table border="1">
 *   <tr><th>Значення</th><th>Що робить на старті</th><th>Де застосовують</th></tr>
 *   <tr><td>{@code validate}</td><td>перевіряє, що таблиці й колонки збігаються з анотаціями</td><td>продакшн (найчастіше)</td></tr>
 *   <tr><td>{@code update}</td><td>додає відсутні таблиці й колонки, нічого не видаляє</td><td>локальна розробка</td></tr>
 *   <tr><td>{@code create}</td><td>видаляє таблиці і створює наново — дані зникають</td><td>демо, прототипи</td></tr>
 *   <tr><td>{@code create-drop}</td><td>як create, а при закритті SessionFactory ще й видаляє</td><td>тести</td></tr>
 *   <tr><td>{@code none}</td><td>нічого; розбіжності вилізуть помилками в запитах</td><td>продакшн з міграціями</td></tr>
 * </table>
 * <p>
 * Синтаксис:
 * <pre>{@code
 * hibernate.hbm2ddl.auto=create          # у hibernate.properties
 *
 * configuration.setProperty(AvailableSettings.HBM2DDL_AUTO, "create");   // у коді
 * }</pre>
 * Параметри {@code @Column} ({@code length}, {@code nullable}, {@code unique})
 * тут нарешті «оживають»: з них Hibernate будує DDL — {@code VARCHAR(100)},
 * {@code NOT NULL}, {@code UNIQUE}. Під час звичайних запитів вони нічого не перевіряють.
 * <p>
 * Аналогія з життя: {@code validate} — інспектор, який звіряє будинок з кресленням;
 * {@code update} — прораб, що добудовує кімнати за новим кресленням;
 * {@code create} — знести і збудувати наново.
 * <p>
 * Реальне застосування: у продакшні — {@code validate} або {@code none}, а схему
 * змінюють міграціями (Flyway, Liquibase): {@code update} не вміє перейменувати
 * колонку і ніколи нічого не видаляє. {@code create-drop} — улюблений режим тестів.
 * <p>
 * <b>Окрема БД.</b> Цей приклад створює і видаляє таблиці, тому працює не з w3schools,
 * а з БД {@code l9_hibernate} (скрипт {@code w3/db/init/02-l9-hibernate.sql}).
 * Якщо volume створено раніше за скрипт — перестворіть БД:
 * {@code cd w3 && docker compose down -v && docker compose up -d}.
 * Наприкінці прикладу таблиць не лишається — його можна запускати скільки завгодно.
 */
public class Example05_SchemaGeneration {

    /** Окрема навчальна БД. Логін і пароль беруться з hibernate.properties. */
    private static final String DEMO_URL = "jdbc:mysql://localhost:3306/l9_hibernate";

    public static void main(String[] args) {
        HibernateUtil.quietLogs();

        // === БЛОК 1. create — таблиця з анотацій ===
        // Сценарій: стартуємо новий проєкт «трекер задач». Таблиці ще немає —l6_product
        // Hibernate створить її з класу Task. Порівняйте DDL у консолі з анотаціями:
        // length = 100 → varchar(100), nullable = false → not null,
        // unique = true → окреме обмеження unique.

        System.out.println("=== 1. create ===");

        try (SessionFactory factory = demoConfig("create")
                .addAnnotatedClass(Task.class)
                .buildSessionFactory()) {

            factory.inTransaction(session -> {
                session.persist(new Task("JIRA-1", "Налаштувати Hibernate"));
                session.persist(new Task("JIRA-2", "Написати першу Entity"));
            });

            // Hibernate:
            //     drop table if exists task
            // Hibernate:
            //     create table task (
            //         id integer not null auto_increment,
            //         code varchar(20) not null,
            //         title varchar(100) not null,
            //         primary key (id)
            //     ) engine=InnoDB
            // Hibernate:
            //     alter table task
            //        add constraint UKtkeh0tonhc8t13k0928epnjp2 unique (code)
            //   ↑ ім'я обмеження — хеш, який згенерував Hibernate
            // Hibernate:
            //     insert ... (2 рази)

            System.out.println("Задач у таблиці: " + countTasks(factory));
            // Задач у таблиці: 2

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 2. update — до Entity додали поле ===
        // Сценарій: замовник попросив пріоритет у задач. У класі TaskV2 з'явилось
        // поле priority. Режим update бачить, що колонки немає, і виконує
        // ALTER TABLE ... ADD COLUMN. Старі рядки на місці, у нової колонки — NULL.

        System.out.println("=== 2. update ===");

        try (SessionFactory factory = demoConfig("update")
                .addAnnotatedClass(TaskV2.class)
                .buildSessionFactory()) {

            System.out.println("Задач у таблиці: " + countTasks(factory));
            // Hibernate:
            //     alter table task
            //        add column priority integer
            // Задач у таблиці: 2   ← дані збереглися

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 3. create-drop — для тестів ===
        // Сценарій: автотест хоче чисту таблицю на старті й нічого не лишити після себе.
        // create-drop видаляє стару таблицю (2 задачі зникають), створює нову,
        // а при закритті SessionFactory видаляє і її.

        System.out.println("=== 3. create-drop ===");

        try (SessionFactory factory = demoConfig("create-drop")
                .addAnnotatedClass(TaskV2.class)
                .buildSessionFactory()) {

            System.out.println("Задач у таблиці: " + countTasks(factory));
            // Задач у таблиці: 0   ← create стер старі дані
            System.out.println("Закриваємо SessionFactory...");

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
            return;
        }
        // Закриваємо SessionFactory...
        // Hibernate:
        //     drop table if exists task

        System.out.println();

        // === БЛОК 4. Перевіряємо: таблиці немає ===
        // Сценарій: переконуємось, що тест прибрав за собою. Режим none — Hibernate
        // схему не чіпає, а ми просто питаємо MySQL нативним SQL-запитом.

        System.out.println("=== 4. Що лишилось у l9_hibernate ===");

        try (SessionFactory factory = demoConfig("none").buildSessionFactory();
             Session session = factory.openSession()) {

            List<String> tables = session
                    .createNativeQuery("SHOW TABLES", String.class)
                    .getResultList();
            System.out.println("Таблиці: " + tables);
            // Таблиці: []

        } catch (PersistenceException e) {
            HibernateUtil.explain(e);
        }
    }

    /**
     * Конфігурація для окремої БД: перекриваємо лише URL і режим hbm2ddl.
     * Ключ — той самий, що в hibernate.properties (hibernate.connection.url),
     * інакше значення з файлу переможе.
     */
    private static Configuration demoConfig(String hbm2ddlMode) {
        return new Configuration()
                .setProperty(AvailableSettings.URL, DEMO_URL)
                .setProperty(AvailableSettings.HBM2DDL_AUTO, hbm2ddlMode);
    }

    private static long countTasks(SessionFactory factory) {
        return factory.fromSession(session -> session
                .createNativeQuery("SELECT COUNT(*) FROM task", Long.class)
                .getSingleResult());
    }

    /** Задача — перша версія Entity. Таблиці під неї ще немає: її створить Hibernate. */
    @Entity(name = "Task")
    @Table(name = "task")
    static class Task {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Integer id;

        @Column(nullable = false, unique = true, length = 20)
        private String code;

        @Column(nullable = false, length = 100)
        private String title;

        Task() {
        }

        Task(String code, String title) {
            this.code = code;
            this.title = title;
        }
    }

    /** Друга версія тієї самої Entity: додалось поле priority. */
    @Entity(name = "TaskV2")
    @Table(name = "task")
    static class TaskV2 {

        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Integer id;

        @Column(nullable = false, unique = true, length = 20)
        private String code;

        @Column(nullable = false, length = 100)
        private String title;

        private Integer priority;   // нове поле → нова колонка

        TaskV2() {
        }
    }
}
