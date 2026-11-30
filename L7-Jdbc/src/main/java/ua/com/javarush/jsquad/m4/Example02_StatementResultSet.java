package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Перший запит</b> — {@code Statement}, {@code executeQuery()}, {@code ResultSet}.
 * <p>
 * Чотири етапи будь-якої JDBC-програми:
 * <ol>
 *     <li>імпортувати класи з {@code java.sql};</li>
 *     <li>відкрити {@code Connection};</li>
 *     <li>створити {@code Statement} і виконати запит методом {@code executeQuery()};</li>
 *     <li>прочитати рядки з {@code ResultSet}.</li>
 * </ol>
 * {@code ResultSet} — не множина (Set), а щось на зразок ітератора: усередині нього
 * є покажчик на поточний рядок. Метод {@code next()} пересуває покажчик на наступний
 * рядок і повертає {@code false}, коли рядки закінчилися.
 * <p>
 * Синтаксис:
 * <pre>{@code
 * try (Statement statement = connection.createStatement();
 *      ResultSet results = statement.executeQuery("SELECT * FROM Shippers")) {
 *
 *     while (results.next()) {
 *         int id = results.getInt(1);            // за номером колонки, рахуємо з 1
 *         String name = results.getString("ShipperName");   // або за іменем
 *     }
 * }
 * }</pre>
 * Аналогія з життя: офіціант у ресторані. {@code Connection} — це ти сів за столик,
 * {@code Statement} — замовлення, яке офіціант несе на кухню, {@code ResultSet} — таця
 * зі стравами. Страви з таці береш по одній: {@code next()} — «наступну, будь ласка».
 * <p>
 * Реальне застосування: список товарів на сторінці магазину, історія платежів у
 * банківському застосунку, звіт для бухгалтерії — усе це запит {@code SELECT} і цикл
 * по {@code ResultSet}.
 * <p>
 * Нумерація колонок у JDBC починається з 1, а не з 0 — так історично склалося в SQL.
 */
public class Example02_StatementResultSet {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery("SELECT * FROM Shippers")) {

                while (results.next()) {
                    int id = results.getInt(1);
                    String name = results.getString(2);
                    System.out.println(results.getRow() + ". " + id + "\t" + name);
                }
            }
            // 1. 1	Speedy Express
            // 2. 2	United Package
            // 3. 3	Federal Shipping

            System.out.println();

            // === БЛОК 2. Читаємо колонки за іменем ===
            // Сценарій: HR просить список працівників. Через пів року хтось додасть
            // у таблицю нову колонку або змінить порядок у SELECT — і getString(2)
            // почне повертати не те. Ім'я колонки такої помилки не боїться.

            String employeesSql = """
                    SELECT EmployeeID, FirstName, LastName
                    FROM Employees
                    ORDER BY EmployeeID
                    LIMIT 4
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(employeesSql)) {

                while (results.next()) {
                    int id = results.getInt("EmployeeID");
                    String firstName = results.getString("FirstName");
                    String lastName = results.getString("LastName");
                    System.out.println(id + ": " + firstName + " " + lastName);
                }
            }
            // 1: Nancy Davolio
            // 2: Andrew Fuller
            // 3: Janet Leverling
            // 4: Margaret Peacock

            System.out.println();

            // === БЛОК 3. Обчислювані колонки: читаємо за псевдонімом (AS) ===
            // Сценарій: маркетолог хоче знати топ-5 країн за кількістю клієнтів.
            // У COUNT(*) немає нормального імені, тому даємо йому псевдонім
            // і звертаємося до колонки саме за ним.

            String countriesSql = """
                    SELECT Country, COUNT(*) AS customers
                    FROM Customers
                    GROUP BY Country
                    ORDER BY customers DESC, Country
                    LIMIT 5
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(countriesSql)) {

                while (results.next()) {
                    String country = results.getString("Country");
                    int customers = results.getInt("customers");
                    System.out.printf("%-10s %d%n", country, customers);
                }
            }
            // USA        13
            // France     11
            // Germany    11
            // Brazil     9
            // UK         7

            System.out.println();

            // === БЛОК 4. Порожній результат — це не помилка ===
            // Сценарій: менеджер шукає клієнтів з України, а їх у базі ще немає.
            // executeQuery() не кидає виняток і не повертає null: ResultSet є,
            // просто перший же next() повертає false.

            String ukraineSql = """
                    SELECT CustomerName
                    FROM Customers
                    WHERE Country = 'Ukraine'
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(ukraineSql)) {


                int found = 0;

                while (results.next()) {
                    System.out.println(results.getString("CustomerName"));
                    found++;
                }

                if (found == 0) {
                    System.out.println("Клієнтів з України не знайдено");
                }
            }
            // Клієнтів з України не знайдено

            System.out.println();

            // === БЛОК 5. Результат з одного рядка: if замість while ===
            // Сценарій: на головній сторінці адмінки треба показати зведення по товарах.
            // Запит з агрегатами без GROUP BY завжди повертає рівно один рядок,
            // але next() однаково потрібен: спочатку покажчик стоїть ПЕРЕД першим рядком.

            String summarySql = """
                    SELECT COUNT(*) AS total, MIN(Price) AS cheapest, MAX(Price) AS priciest
                    FROM Products
                    """;

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(summarySql)) {

                if (results.next()) {
                    System.out.println("Товарів:      " + results.getInt("total"));
                    System.out.println("Найдешевший:  " + results.getDouble("cheapest"));
                    System.out.println("Найдорожчий:  " + results.getDouble("priciest"));
                }
            }
            // Товарів:      77
            // Найдешевший:  2.5
            // Найдорожчий:  263.5

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }
}
