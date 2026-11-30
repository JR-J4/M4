package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Помилки підключення</b> — чотири причини, з яких
 * {@code DriverManager.getConnection()} кидає виняток.
 * <pre>{@code
 * 1. Драйвер не знайдено     No suitable driver found for ...
 * 2. Сервер недоступний      Communications link failure
 * 3. Немає такої бази даних  Unknown database '...' / Access denied ... to database '...'
 * 4. Не той логін чи пароль  Access denied for user '...'
 * }</pre>
 * Синтаксис: у кожного {@code SQLException} є три джерела інформації:
 * <pre>{@code
 * e.getMessage()     текст помилки
 * e.getSQLState()    стандартний п'ятисимвольний код; перші два символи — клас помилки
 * e.getErrorCode()   числовий код конкретної СУБД (у MySQL: 1045, 1049, ...)
 * }</pre>
 * Аналогія з життя: кур'єр не зміг доставити посилку. Причини різні — немає такої
 * служби доставки (драйвер), немає такого будинку (хост), немає такої квартири
 * (база), двері не відчинили (пароль). Від причини залежить, що робити далі.
 * <p>
 * Реальне застосування: «застосунок не стартує» — найчастіша проблема після
 * деплою. Хто вміє читати ці чотири повідомлення, знаходить причину за хвилину:
 * одруківка в конфігу, не піднятий контейнер, не ті креденшели.
 * <p>
 * У кожному блоці URL навмисно зламаний — так робити не треба, це демонстрація.
 */
public class Example08_ConnectionErrors {

    public static void main(String[] args) {

        // Спочатку перевіряємо, що з правильними параметрами база відповідає.
        // Інакше всі блоки показали б ту саму помилку — «сервер недоступний».
        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            System.out.println("Правильні параметри працюють, база: " + connection.getCatalog());
            // Правильні параметри працюють, база: w3schools

        } catch (SQLException e) {
            DbConfig.explain(e);
            return;
        }

        System.out.println();

        // === БЛОК 1. Драйвер не знайдено ===
        // Сценарій: в URL замість «jdbc:mysql:» надрукували «jdbc_mysql:».
        // DriverManager обирає драйвер за початком URL — а з таким початком
        // не вміє працювати жоден. Та сама помилка буде, якщо забути додати
        // залежність mysql-connector-j у pom.xml.

        tryConnect("jdbc_mysql://localhost:3306/w3schools", DbConfig.USER, DbConfig.PASSWORD);
        // URL:      jdbc_mysql://localhost:3306/w3schools
        // Виняток:  SQLException
        // Message:  No suitable driver found for jdbc_mysql://localhost:3306/w3schools
        // SQLState: 08001, код MySQL: 0

        System.out.println();

        // === БЛОК 2. Сервер недоступний ===
        // Сценарій: одруківка в порту (3307 замість 3306) або контейнер із базою
        // не запущений. Драйвер є, але на тому кінці ніхто не відповідає.
        // Те саме повідомлення буде й для неправильного імені хоста.

        tryConnect("jdbc:mysql://localhost:3307/w3schools?connectTimeout=3000",
                DbConfig.USER, DbConfig.PASSWORD);
        // URL:      jdbc:mysql://localhost:3307/w3schools?connectTimeout=3000
        // Виняток:  CommunicationsException
        // Message:  Communications link failure
        // SQLState: 08S01, код MySQL: 0

        System.out.println();

        // === БЛОК 3. Немає такої бази даних ===
        // Сценарій: у конфігу залишилося ім'я бази з іншого проєкту — supershop3.
        // Увага на текст: адміністратор (root) побачив би чесне
        //   Unknown database 'supershop3'            (SQLState 42000, код 1049)
        // а звичайному користувачеві w3 сервер не каже, чи існує база, до якої
        // він не має прав, — і відповідає «доступ заборонено».

        tryConnect("jdbc:mysql://localhost:3306/supershop3", DbConfig.USER, DbConfig.PASSWORD);
        // URL:      jdbc:mysql://localhost:3306/supershop3
        // Виняток:  SQLSyntaxErrorException
        // Message:  Access denied for user 'w3'@'%' to database 'supershop3'
        // SQLState: 42000, код MySQL: 1044

        System.out.println();

        // === БЛОК 4. Неправильний логін або пароль ===
        // Сценарій: пароль скопіювали з лекції («secret»), а в нашій базі він інший.
        // «using password: YES» означає лише, що пароль БУЛО передано, а не що він правильний.

        tryConnect(DbConfig.URL, DbConfig.USER, "secret");
        // URL:      jdbc:mysql://localhost:3306/w3schools
        // Виняток:  SQLException
        // Message:  Access denied for user 'w3'@'172.29.0.1' (using password: YES)
        // SQLState: 28000, код MySQL: 1045

        System.out.println();

        // === БЛОК 5. Підказка користувачеві за класом SQLState ===
        // Сценарій: застосунок на старті має не вивалити стектрейс на пів екрана,
        // а написати, що саме перевірити. Перші два символи SQLState кажуть,
        // до якої групи належить помилка.

        String[] urls = {
                "jdbc_mysql://localhost:3306/w3schools",
                "jdbc:mysql://localhost:3307/w3schools?connectTimeout=3000",
                "jdbc:mysql://localhost:3306/supershop3",
                DbConfig.URL
        };
        String[] passwords = {DbConfig.PASSWORD, DbConfig.PASSWORD, DbConfig.PASSWORD, "secret"};

        for (int i = 0; i < urls.length; i++) {
            try (Connection connection = DriverManager.getConnection(urls[i], DbConfig.USER, passwords[i])) {
                System.out.println("Підключилися до " + connection.getCatalog());
            } catch (SQLException e) {
                System.out.println((i + 1) + ". " + hint(e));
            }
        }
        // 1. Перевір URL і чи запущений сервер БД (SQLState 08001)
        // 2. Перевір URL і чи запущений сервер БД (SQLState 08S01)
        // 3. Перевір ім'я бази даних і права користувача (SQLState 42000)
        // 4. Перевір логін і пароль (SQLState 28000)
    }

    /** Пробує підключитися і друкує все, що SQLException знає про причину відмови. */
    private static void tryConnect(String url, String user, String password) {
        System.out.println("URL:      " + url);

        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            System.out.println("Підключилися до " + connection.getCatalog() + " — помилки немає");
        } catch (SQLException e) {
            System.out.println("Виняток:  " + e.getClass().getSimpleName());
            System.out.println("Message:  " + DbConfig.firstLine(e.getMessage()));
            System.out.println("SQLState: " + e.getSQLState() + ", код MySQL: " + e.getErrorCode());
        }
    }

    /** Перетворює клас SQLState на пораду, зрозумілу без знання JDBC. */
    private static String hint(SQLException e) {
        String sqlState = e.getSQLState();
        String sqlStateClass = sqlState == null ? "" : sqlState.substring(0, 2);

        String advice = switch (sqlStateClass) {
            case "08" -> "Перевір URL і чи запущений сервер БД";
            case "28" -> "Перевір логін і пароль";
            case "42" -> "Перевір ім'я бази даних і права користувача";
            default -> "Невідома помилка: " + DbConfig.firstLine(e.getMessage());
        };

        return advice + " (SQLState " + sqlState + ")";
    }
}
