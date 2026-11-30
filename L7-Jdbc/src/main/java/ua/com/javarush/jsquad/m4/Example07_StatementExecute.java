package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Три методи Statement</b> — {@code executeQuery()}, {@code executeUpdate()}
 * і {@code execute()}.
 * <p>
 * Усі SQL-запити діляться на дві групи:
 * <ul>
 *     <li>отримання даних — {@code SELECT};</li>
 *     <li>зміна даних — {@code INSERT}, {@code UPDATE}, {@code DELETE}
 *     (сюди ж потрапляє DDL: {@code CREATE TABLE}, {@code DROP TABLE}).</li>
 * </ul>
 * Синтаксис:
 * <pre>{@code
 * ResultSet results = statement.executeQuery("SELECT ...");    // повертає рядки
 * int changedRows   = statement.executeUpdate("UPDATE ...");   // повертає кількість змінених рядків
 * boolean hasRows   = statement.execute("будь-який запит");    // true — це був запит на отримання даних
 *
 * if (hasRows) {
 *     ResultSet results = statement.getResultSet();
 * } else {
 *     int changedRows = statement.getUpdateCount();
 * }
 * }</pre>
 * Аналогія з життя: бібліотека. {@code executeQuery()} — «дайте книжки про Java»:
 * отримуєш стос книжок. {@code executeUpdate()} — «спишіть усі порвані книжки»:
 * у відповідь чуєш лише число — скільки списали. {@code execute()} — записка
 * невідомого змісту: бібліотекар спершу читає, що в ній, а потім вирішує, що віддати.
 * <p>
 * Реальне застосування: {@code executeUpdate()} — реєстрація користувача, оплата
 * замовлення, видалення коментаря. За числом, яке він повертає, перевіряють, чи
 * зміна справді відбулася: «оновлено 0 рядків» означає «такого замовлення немає».
 * {@code execute()} потрібен там, де запит наперед невідомий: SQL-консоль в IDE,
 * інструменти міграції бази.
 * <p>
 * Приклад працює на власній таблиці {@code l7_task}: сам створює і сам видаляє,
 * таблиці w3schools не змінює.
 * <p>
 * Значення вписані прямо в текст запитів — це лише для знайомства зі Statement.
 * Щойно в запит треба підставити дані користувача, беруть {@code PreparedStatement}
 * (лекція 8); склеювати SQL з рядків не можна.
 */
public class Example07_StatementExecute {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("DROP TABLE IF EXISTS l7_task");

            try {

                // === БЛОК 1. executeUpdate() і DDL ===
                // Сценарій: команда заводить таблицю для списку завдань.
                // CREATE TABLE рядків не змінює, тому executeUpdate() повертає 0.

                int created = statement.executeUpdate("""
                        CREATE TABLE l7_task (
                            id    INT PRIMARY KEY AUTO_INCREMENT,
                            title VARCHAR(100) NOT NULL,
                            done  BOOLEAN NOT NULL DEFAULT FALSE
                        )
                        """);

                System.out.println("CREATE TABLE повернув: " + created);
                // CREATE TABLE повернув: 0

                System.out.println();

                // === БЛОК 2. INSERT: скільки рядків додано ===
                // Сценарій: на плануванні спринту тімлід записує три завдання.

                int inserted = statement.executeUpdate("""
                        INSERT INTO l7_task (title)
                        VALUES ('Налаштувати Docker'),
                               ('Написати перший SELECT'),
                               ('Підключити JDBC-драйвер')
                        """);

                System.out.println("Додано рядків: " + inserted);
                // Додано рядків: 3

                System.out.println();

                // === БЛОК 3. UPDATE: скільки рядків змінено ===
                // Сценарій: розробник закрив два перші завдання. Потім хтось
                // спробував закрити завдання №99, якого не існує. Це не помилка:
                // запит виконався, просто під умову не підійшов жоден рядок.

                int updated = statement.executeUpdate("""
                        UPDATE l7_task
                        SET done = TRUE
                        WHERE id IN (1, 2)
                        """);

                System.out.println("Закрито завдань: " + updated);
                // Закрито завдань: 2

                int updatedNothing = statement.executeUpdate("""
                        UPDATE l7_task
                        SET done = TRUE
                        WHERE id = 99
                        """);

                if (updatedNothing == 0) {
                    System.out.println("Завдання №99 не знайдено — нічого не змінено");
                }
                // Завдання №99 не знайдено — нічого не змінено

                System.out.println();

                // === БЛОК 4. executeQuery(): читаємо, що вийшло ===
                // Сценарій: на стендапі дивимося стан завдань.
                // BOOLEAN у MySQL — це TINYINT(1), а getBoolean() перетворює 1/0 на true/false.

                printTasks(statement);
                // 1. [x] Налаштувати Docker
                // 2. [x] Написати перший SELECT
                // 3. [ ] Підключити JDBC-драйвер

                System.out.println();

                // === БЛОК 5. DELETE: скільки рядків видалено ===
                // Сценарій: наприкінці спринту закриті завдання прибирають зі списку.

                int deleted = statement.executeUpdate("""
                        DELETE FROM l7_task
                        WHERE done = TRUE
                        """);

                System.out.println("Видалено завдань: " + deleted);
                printTasks(statement);
                // Видалено завдань: 2
                // 3. [ ] Підключити JDBC-драйвер

                System.out.println();

                // === БЛОК 6. execute(): запит невідомого типу ===
                // Сценарій: пишемо мініконсоль — користувач вводить будь-який SQL,
                // а ми не знаємо наперед, чи це вибірка, чи зміна даних.
                // Введення імітуємо масивом (без Scanner).

                String[] consoleInput = {
                        "SELECT title FROM l7_task",
                        "UPDATE l7_task SET done = TRUE",
                        "SHOW TABLES LIKE 'l7%'"
                };

                for (String sql : consoleInput) {
                    System.out.println("> " + sql);

                    boolean hasRows = statement.execute(sql);

                    if (hasRows) {
                        try (ResultSet results = statement.getResultSet()) {
                            while (results.next()) {
                                System.out.println("  " + results.getString(1));
                            }
                        }
                    } else {
                        System.out.println("  змінено рядків: " + statement.getUpdateCount());
                    }
                }
                // > SELECT title FROM l7_task
                //   Підключити JDBC-драйвер
                // > UPDATE l7_task SET done = TRUE
                //   змінено рядків: 1
                // > SHOW TABLES LIKE 'l7%'
                //   l7_task

                System.out.println();

                // === БЛОК 7. Переплутали метод — виняток ===
                // Сценарій: скопіювали рядок з executeQuery() і вставили в нього UPDATE.
                // Драйвер помічає це ще до відправлення на сервер: запит не виконується.

                try {
                    statement.executeQuery("UPDATE l7_task SET done = FALSE");
                } catch (SQLException e) {
                    System.out.println("executeQuery(UPDATE):  " + e.getMessage());
                }
                // executeQuery(UPDATE):  Statement.executeQuery() cannot issue statements that do not produce result sets.

                try {
                    statement.executeUpdate("SELECT * FROM l7_task");
                } catch (SQLException e) {
                    System.out.println("executeUpdate(SELECT): " + e.getMessage());
                }
                // executeUpdate(SELECT): Statement.executeUpdate() or Statement.executeLargeUpdate() cannot issue statements that produce result sets.

            } finally {
                // Прибираємо за собою, навіть якщо посередині стався виняток
                statement.executeUpdate("DROP TABLE IF EXISTS l7_task");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Друкує всі завдання: номер, позначку «виконано» і назву. */
    private static void printTasks(Statement statement) throws SQLException {
        String sql = """
                SELECT id, title, done
                FROM l7_task
                ORDER BY id
                """;

        try (ResultSet results = statement.executeQuery(sql)) {
            while (results.next()) {
                String mark = results.getBoolean("done") ? "[x]" : "[ ]";
                System.out.println(results.getInt("id") + ". " + mark + " " + results.getString("title"));
            }
        }
    }
}
