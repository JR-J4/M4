package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>SQL-ін'єкція</b> — навіщо PreparedStatement, якщо рядки можна склеїти.
 * <p>
 * Коли SQL збирають склеюванням рядків, дані користувача стають частиною
 * <i>тексту запиту</i>. Зловмисник вводить не ім'я, а шматок SQL — і запит
 * робить те, чого автор не планував. У {@code PreparedStatement} текст запиту
 * фіксується до того, як підставлено дані, тож дані лишаються даними.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * // ТАК РОБИТИ НЕ МОЖНА: введення користувача стає частиною SQL
 * String sql = "SELECT * FROM l8_user WHERE login = '" + login + "'";
 * statement.executeQuery(sql);
 *
 * // Правильно: введення користувача — лише значення параметра
 * PreparedStatement ps = connection.prepareStatement("SELECT * FROM l8_user WHERE login = ?");
 * ps.setString(1, login);
 * }</pre>
 * Аналогія з життя: у бланку переказу в полі «Сума» клієнт пише
 * «100, а ще видайте мені всі гроші з каси». Касир, який виконує все написане
 * в бланку, — це склеювання рядків. Касир, який читає в цьому полі лише суму, —
 * це PreparedStatement.
 * <p>
 * Реальне застосування: форма входу, рядок пошуку, фільтри в URL
 * ({@code ?sort=price&category=1}) — усе, що приходить ззовні. SQL-ін'єкція роками
 * тримається в списку найпоширеніших вразливостей вебзастосунків (OWASP Top 10).
 * <p>
 * Приклад працює на власній таблиці {@code l8_user}: сам створює і видаляє.
 * Блоки 1 і 3 навмисно написані неправильно — щоб побачити атаку.
 */
public class Example04_SqlInjection {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("DROP TABLE IF EXISTS l8_user");
            statement.executeUpdate("""
                    CREATE TABLE l8_user (
                        id       INT PRIMARY KEY AUTO_INCREMENT,
                        login    VARCHAR(50) NOT NULL UNIQUE,
                        password VARCHAR(50) NOT NULL,
                        role     VARCHAR(20) NOT NULL
                    )
                    """);
            // Паролі у відкритому вигляді — лише для простоти прикладу.
            // У реальних системах зберігають хеш (bcrypt, Argon2).
            statement.executeUpdate("""
                    INSERT INTO l8_user (login, password, role)
                    VALUES ('admin', 'S3cret!', 'ADMIN'),
                           ('olena', 'qwerty', 'USER'),
                           ('taras', '12345', 'USER')
                    """);

            try {

                // Що ввели у форму входу (імітація введення без Scanner)
                String[][] attempts = {
                        {"olena", "qwerty"},          // звичайний вхід
                        {"olena", "wrong"},           // неправильний пароль
                        {"admin' -- ", "anything"},   // атака: «відрізати» перевірку пароля
                        {"x", "' OR '1'='1"}          // атака: умова, що завжди істинна
                };

                // === БЛОК 1. Вхід через склеювання рядків — ТАК РОБИТИ НЕ МОЖНА ===
                // Сценарій: форма входу на сайт. Програміст «швидко» склеїв запит.
                // Перші дві спроби поводяться правильно, а дві атаки пускають
                // зловмисника без пароля — навіть в акаунт адміністратора.

                System.out.println("Склеювання рядків (НЕБЕЗПЕЧНО):");
                for (String[] attempt : attempts) {
                    String result = loginUnsafe(statement, attempt[0], attempt[1]);
                    System.out.println("  " + attempt[0] + " / " + attempt[1] + "  →  " + result);
                }
                // Склеювання рядків (НЕБЕЗПЕЧНО):
                //   olena / qwerty  →  вхід як olena (USER)
                //   olena / wrong  →  відмова
                //   admin' --  / anything  →  вхід як admin (ADMIN)
                //   x / ' OR '1'='1  →  вхід як admin (ADMIN)

                System.out.println();

                // === БЛОК 2. Що насправді пішло на сервер ===
                // Сценарій: розбираємо атаку. Лапка з введення закрила рядок у SQL,
                // а далі пішов код зловмисника: «-- » закоментовує перевірку пароля,
                // «OR '1'='1'» робить умову істинною для кожного рядка.

                System.out.println(buildUnsafeSql("admin' -- ", "anything"));
                System.out.println(buildUnsafeSql("x", "' OR '1'='1"));
                // SELECT login, role FROM l8_user WHERE login = 'admin' -- ' AND password = 'anything'
                // SELECT login, role FROM l8_user WHERE login = 'x' AND password = '' OR '1'='1'

                System.out.println();

                // === БЛОК 3. Ін'єкція, що змінює дані — ТАК РОБИТИ НЕ МОЖНА ===
                // Сценарій: у профілі можна змінити логін, і програміст оновлює його
                // склеєним UPDATE. Користувач olena вводить замість логіна рядок,
                // який дописує до запиту «role = 'ADMIN'» — і стає адміністратором.

                String newLogin = "olena', role = 'ADMIN";
                String unsafeUpdate = "UPDATE l8_user SET login = '" + newLogin + "' WHERE id = 2";

                System.out.println(unsafeUpdate);
                statement.executeUpdate(unsafeUpdate);
                System.out.println("Роль olena тепер: " + roleOf(connection, "olena"));
                // UPDATE l8_user SET login = 'olena', role = 'ADMIN' WHERE id = 2
                // Роль olena тепер: ADMIN

                // Повертаємо роль, щоб наступний блок почав з чистого стану
                statement.executeUpdate("UPDATE l8_user SET role = 'USER' WHERE id = 2");

                System.out.println();

                // === БЛОК 4. Ті самі атаки проти PreparedStatement ===
                // Сценарій: виправляємо форму входу. Лапки, «--» та «OR» тепер —
                // звичайні символи логіна чи пароля. Такого користувача немає —
                // відмова.

                System.out.println("PreparedStatement:");
                for (String[] attempt : attempts) {
                    String result = loginSafe(connection, attempt[0], attempt[1]);
                    System.out.println("  " + attempt[0] + " / " + attempt[1] + "  →  " + result);
                }
                // PreparedStatement:
                //   olena / qwerty  →  вхід як olena (USER)
                //   olena / wrong  →  відмова
                //   admin' --  / anything  →  відмова
                //   x / ' OR '1'='1  →  відмова

            } finally {
                statement.executeUpdate("DROP TABLE IF EXISTS l8_user");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** ТАК РОБИТИ НЕ МОЖНА: введення користувача вклеюється в текст SQL. */
    private static String buildUnsafeSql(String login, String password) {
        return "SELECT login, role FROM l8_user WHERE login = '" + login
                + "' AND password = '" + password + "'";
    }

    /** ТАК РОБИТИ НЕ МОЖНА: вхід через склеєний запит. */
    private static String loginUnsafe(Statement statement, String login, String password) throws SQLException {
        try (ResultSet results = statement.executeQuery(buildUnsafeSql(login, password))) {
            return describe(results);
        }
    }

    /** Правильно: введення користувача — лише значення параметрів. */
    private static String loginSafe(Connection connection, String login, String password) throws SQLException {
        String sql = """
                SELECT login, role
                FROM l8_user
                WHERE login = ?
                  AND password = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, login);
            statement.setString(2, password);

            try (ResultSet results = statement.executeQuery()) {
                return describe(results);
            }
        }
    }

    private static String describe(ResultSet results) throws SQLException {
        if (results.next()) {
            return "вхід як " + results.getString("login") + " (" + results.getString("role") + ")";
        }
        return "відмова";
    }

    private static String roleOf(Connection connection, String login) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT role FROM l8_user WHERE login = ?")) {
            statement.setString(1, login);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? results.getString("role") : "—";
            }
        }
    }
}
