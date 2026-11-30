package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DataTruncation;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLSyntaxErrorException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>SQLException</b> — помилки під час роботи з уже відкритим з'єднанням.
 * <p>
 * З'єднання встановилося, але сам запит може не виконатися: одруківка в SQL,
 * дублікат унікального значення, задовгий рядок. На всі ці випадки в JDBC є
 * {@code java.sql.SQLException} і його спеціалізовані нащадки:
 * <pre>{@code
 * SQLSyntaxErrorException                    помилка в тексті запиту, немає таблиці чи колонки (SQLState 42)
 * SQLIntegrityConstraintViolationException   порушено обмеження: UNIQUE, NOT NULL, FOREIGN KEY (SQLState 23)
 * DataTruncation                             дані не влазять у колонку (SQLState 22)
 * SQLDataException                           помилка перетворення даних (SQLState 22)
 * SQLNonTransientConnectionException         проблеми зі з'єднанням (SQLState 08)
 * SQLFeatureNotSupportedException            СУБД або драйвер не підтримує цю можливість
 * BatchUpdateException                       помилка під час групового запиту
 * }</pre>
 * Синтаксис: ловимо від найконкретнішого винятку до загального:
 * <pre>{@code
 * try {
 *     statement.executeUpdate(sql);
 * } catch (SQLIntegrityConstraintViolationException e) {
 *     // порушено обмеження таблиці
 * } catch (SQLException e) {
 *     // усе інше
 * }
 * }</pre>
 * Аналогія з життя: банкомат. «Невірний ПІН», «недостатньо коштів», «картка
 * прострочена» — усе це відмови, але клієнтові треба сказати, яка саме, бо від
 * цього залежить, що йому робити далі.
 * <p>
 * Реальне застосування: форма реєстрації. «Такий email уже зареєстрований» — це
 * перехоплений {@code SQLIntegrityConstraintViolationException}, показаний людською
 * мовою, а не «помилка 500».
 * <p>
 * У лекції для {@code SQLIntegrityConstraintViolationException} вказано SQLState 22.
 * Насправді його клас — 23, а 22 — це помилки даних ({@code DataTruncation},
 * {@code SQLDataException}); у блоках 3 і 4 це видно з реального виводу.
 * <p>
 * Блоки 3–5 працюють на власній таблиці {@code l7_user}: приклад сам її створює
 * і сам видаляє. Значення вписані прямо в SQL, бо {@code PreparedStatement} —
 * тема лекції 8.
 */
public class Example09_SqlException {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            // === БЛОК 1. Анатомія SQLException: одруківка в запиті ===
            // Сценарій: поспішали й написали FORM замість FROM. Запит іде на сервер,
            // сервер не може його розібрати й повертає помилку синтаксису.

            try {
                statement.executeQuery("SELECT * FORM Products");
            } catch (SQLException e) {
                describe(e);
            }
            // Виняток:  SQLSyntaxErrorException
            // Message:  You have an error in your SQL syntax; check the manual that corresponds to your MySQL server version for the right syntax to use near 'FORM Products' at line 1
            // SQLState: 42000, код MySQL: 1064

            System.out.println();

            // === БЛОК 2. Немає такої таблиці або колонки ===
            // Сценарій: скопіювали запит із лекції, де таблиця зветься product,
            // а в нашій базі вона Products. Синтаксис правильний, але сервер
            // не знає такого імені. Клас винятку той самий — SQLSyntaxErrorException,
            // розрізняти випадки допомагає SQLState.

            try {
                statement.executeQuery("SELECT * FROM product");
            } catch (SQLException e) {
                describe(e);
            }
            // Виняток:  SQLSyntaxErrorException
            // Message:  Table 'w3schools.product' doesn't exist
            // SQLState: 42S02, код MySQL: 1146

            System.out.println();

            try {
                statement.executeQuery("SELECT Cost FROM Products");
            } catch (SQLException e) {
                describe(e);
            }
            // Виняток:  SQLSyntaxErrorException
            // Message:  Unknown column 'Cost' in 'field list'
            // SQLState: 42S22, код MySQL: 1054

            System.out.println();

            statement.executeUpdate("DROP TABLE IF EXISTS l7_user");

            try {
                statement.executeUpdate("""
                        CREATE TABLE l7_user (
                            id    INT PRIMARY KEY AUTO_INCREMENT,
                            email VARCHAR(30) NOT NULL UNIQUE,
                            name  VARCHAR(10) NOT NULL
                        )
                        """);

                statement.executeUpdate("""
                        INSERT INTO l7_user (email, name)
                        VALUES ('olena@example.com', 'Olena')
                        """);

                // === БЛОК 3. Порушення обмежень таблиці ===
                // Сценарій: користувач двічі натиснув «Зареєструватися» — другий запит
                // приносить той самий email, а на колонці стоїть UNIQUE.
                // Потім зламана форма надсилає NULL у колонку з NOT NULL.

                try {
                    statement.executeUpdate("""
                            INSERT INTO l7_user (email, name)
                            VALUES ('olena@example.com', 'Olena 2')
                            """);
                } catch (SQLException e) {
                    describe(e);
                }
                // Виняток:  SQLIntegrityConstraintViolationException
                // Message:  Duplicate entry 'olena@example.com' for key 'l7_user.email'
                // SQLState: 23000, код MySQL: 1062

                System.out.println();

                try {
                    statement.executeUpdate("""
                            INSERT INTO l7_user (email, name)
                            VALUES (NULL, 'Taras')
                            """);
                } catch (SQLException e) {
                    describe(e);
                }
                // Виняток:  SQLIntegrityConstraintViolationException
                // Message:  Column 'email' cannot be null
                // SQLState: 23000, код MySQL: 1048

                System.out.println();

                // === БЛОК 4. Дані не влазять у колонку ===
                // Сценарій: колонка name розрахована на 10 символів, а користувач
                // ввів подвійне ім'я на 21. MySQL не обрізає рядок мовчки, а відмовляє.
                // MysqlDataTruncation — клас драйвера, нащадок java.sql.DataTruncation.

                try {
                    statement.executeUpdate("""
                            INSERT INTO l7_user (email, name)
                            VALUES ('max@example.com', 'Maksymilian-Oleksandr')
                            """);
                } catch (SQLException e) {
                    describe(e);
                    System.out.println("Це DataTruncation: " + (e instanceof DataTruncation));
                }
                // Виняток:  MysqlDataTruncation
                // Message:  Data truncation: Data too long for column 'name' at row 1
                // SQLState: 22001, код MySQL: 1406
                // Це DataTruncation: true

                System.out.println();

                // === БЛОК 5. Ловимо від конкретного до загального ===
                // Сценарій: обробник форми реєстрації. Кожна заявка — готовий INSERT
                // (імітуємо масивом). Користувач має побачити зрозумілу причину відмови,
                // а не текст із бази.

                String[] registrations = {
                        "INSERT INTO l7_user (email, name) VALUES ('ivan@example.com', 'Ivan')",
                        "INSERT INTO l7_user (email, name) VALUES ('olena@example.com', 'Olena')",
                        "INSERT INTO l7_user (email, name) VALUES ('max@example.com', 'Maksymilian-Oleksandr')",
                        "INSERT INOT l7_user (email, name) VALUES ('petro@example.com', 'Petro')"
                };

                for (int i = 0; i < registrations.length; i++) {
                    System.out.print("Заявка " + (i + 1) + ": ");

                    try {
                        statement.executeUpdate(registrations[i]);
                        System.out.println("користувача зареєстровано");

                    } catch (SQLIntegrityConstraintViolationException e) {
                        System.out.println("такий email уже зареєстрований");

                    } catch (DataTruncation e) {
                        System.out.println("ім'я задовге, максимум 10 символів");

                    } catch (SQLSyntaxErrorException e) {
                        System.out.println("помилка в нашому коді — це лог для розробника: "
                                + "SQLState " + e.getSQLState());

                    } catch (SQLException e) {
                        System.out.println("щось пішло не так, спробуйте пізніше");
                    }
                }
                // Заявка 1: користувача зареєстровано
                // Заявка 2: такий email уже зареєстрований
                // Заявка 3: ім'я задовге, максимум 10 символів
                // Заявка 4: помилка в нашому коді — це лог для розробника: SQLState 42000

            } finally {
                // Прибираємо за собою, навіть якщо посередині стався виняток
                statement.executeUpdate("DROP TABLE IF EXISTS l7_user");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Друкує три головні речі, які треба знати про SQLException. */
    private static void describe(SQLException e) {
        System.out.println("Виняток:  " + e.getClass().getSimpleName());
        System.out.println("Message:  " + e.getMessage());
        System.out.println("SQLState: " + e.getSQLState() + ", код MySQL: " + e.getErrorCode());
    }
}
