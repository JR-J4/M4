package ua.com.javarush.jsquad.m4;

import java.io.StringWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.sql.RowSet;
import javax.sql.rowset.CachedRowSet;
import javax.sql.rowset.FilteredRowSet;
import javax.sql.rowset.JdbcRowSet;
import javax.sql.rowset.JoinRowSet;
import javax.sql.rowset.Predicate;
import javax.sql.rowset.RowSetFactory;
import javax.sql.rowset.RowSetProvider;
import javax.sql.rowset.WebRowSet;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>RowSet</b> — ResultSet, який уміє більше.
 * <p>
 * {@code RowSet} розширює {@code ResultSet}: усі знайомі {@code next()},
 * {@code getString()}, {@code absolute()} працюють і тут. Плюс з'являються
 * можливості, яких у ResultSet немає. Реалізації створює {@code RowSetFactory}:
 * <ul>
 *     <li>{@code JdbcRowSet} — «підключений»: обгортка над ResultSet, тримає з'єднання;</li>
 *     <li>{@code CachedRowSet} — «відключений»: копіює дані в пам'ять і працює
 *         без з'єднання;</li>
 *     <li>{@code FilteredRowSet} — CachedRowSet з фільтром рядків;</li>
 *     <li>{@code JoinRowSet} — з'єднує кілька RowSet, як JOIN, але в пам'яті;</li>
 *     <li>{@code WebRowSet} — CachedRowSet, який уміє писати й читати XML.</li>
 * </ul>
 * Синтаксис:
 * <pre>{@code
 * RowSetFactory factory = RowSetProvider.newFactory();
 *
 * try (CachedRowSet rows = factory.createCachedRowSet()) {
 *     rows.setUrl(url);
 *     rows.setUsername(user);
 *     rows.setPassword(password);
 *     rows.setCommand("SELECT * FROM Products WHERE CategoryID = ?");
 *     rows.setInt(1, 1);
 *     rows.execute();          // підключився, прочитав усе, відключився
 *
 *     while (rows.next()) { ... }
 * }
 * }</pre>
 * Аналогія з життя: ResultSet — розмова телефоном: поки триває дзвінок, ти
 * отримуєш інформацію. CachedRowSet — фото документа: сфотографував, поклав
 * слухавку й роздивляєшся скільки завгодно, навіть без зв'язку.
 * <p>
 * Реальне застосування: у сучасних проєктах RowSet трапляється рідко — дані
 * зазвичай одразу перекладають у Java-об'єкти (DTO, Entity) і працюють уже з ними;
 * саме це робить Hibernate (лекції 9–16). RowSet зустрічається в настільних
 * Swing-застосунках і старому корпоративному коді.
 * <p>
 * У лекції RowSet названо заміною «застарілого ResultSet». Насправді ResultSet
 * не застарів і лишається основним способом читання даних у JDBC; RowSet —
 * надбудова над ним для окремих задач.
 * <p>
 * Приклад тільки читає дані w3schools. Пакет {@code javax.sql.rowset} — частина JDK
 * (модуль {@code java.sql.rowset}), окремих залежностей не потрібно.
 */
public class Example09_RowSet {

    public static void main(String[] args) {

        try {
            RowSetFactory factory = RowSetProvider.newFactory();

            // === БЛОК 1. CachedRowSet працює без з'єднання ===
            // Сценарій: мобільний застосунок торгового агента. Зранку, поки є
            // інтернет, завантажує клієнтів свого міста, а далі працює зі
            // списком офлайн. З'єднання закрите, а дані можна гортати в обидва боки.

            try (CachedRowSet customers = factory.createCachedRowSet()) {

                try (Connection connection = DriverManager.getConnection(
                        DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
                     PreparedStatement statement = connection.prepareStatement("""
                             SELECT CustomerName, ContactName
                             FROM Customers
                             WHERE City = ?
                             ORDER BY CustomerName
                             """)) {

                    statement.setString(1, "London");

                    try (ResultSet results = statement.executeQuery()) {
                        customers.populate(results);   // скопіювати ResultSet у пам'ять
                    }
                }
                // Тут з'єднання вже закрите

                System.out.println("Клієнтів у Лондоні: " + customers.size());

                customers.last();
                System.out.println("Останній:  " + customers.getString("CustomerName"));
                customers.first();
                System.out.println("Перший:    " + customers.getString("CustomerName"));
                customers.absolute(3);
                System.out.println("Третій:    " + customers.getString("CustomerName")
                        + " (" + customers.getString("ContactName") + ")");
            }
            // Клієнтів у Лондоні: 6
            // Останній:  Seven Seas Imports
            // Перший:    Around the Horn
            // Третій:    Consolidated Holdings (Elizabeth Brown)

            System.out.println();

            // === БЛОК 2. RowSet сам відкриває і закриває з'єднання ===
            // Сценарій: те саме, але коротше. CachedRowSet отримує URL, логін,
            // запит з параметрами — і сам підключається, читає і відключається.

            try (CachedRowSet products = factory.createCachedRowSet()) {
                configure(products);
                products.setCommand("""
                        SELECT ProductName, Price
                        FROM Products
                        WHERE CategoryID = ?
                          AND Price > ?
                        ORDER BY Price DESC
                        """);
                products.setInt(1, 1);
                products.setDouble(2, 18);
                products.execute();

                while (products.next()) {
                    System.out.println(products.getString("ProductName") + ": " + products.getDouble("Price"));
                }
            }
            // Côte de Blaye: 263.5
            // Ipoh Coffee: 46.0
            // Chang: 19.0

            System.out.println();

            // === БЛОК 3. FilteredRowSet: фільтр без нового запиту ===
            // Сценарій: на сторінці каталогу вже завантажені всі товари, а
            // користувач клацає «тільки до 10». Не йдемо в базу ще раз, а
            // фільтруємо те, що є в пам'яті. Фільтр — об'єкт Predicate.

            try (FilteredRowSet products = factory.createFilteredRowSet()) {
                configure(products);
                products.setCommand("""
                        SELECT ProductName, Price
                        FROM Products
                        WHERE CategoryID = 3
                        ORDER BY Price
                        """);
                products.execute();

                System.out.println("Солодощів усього: " + products.size());

                products.setFilter(new PriceAtMost(10));
                products.beforeFirst();

                System.out.println("З них до 10:");
                while (products.next()) {
                    System.out.println("  " + products.getString("ProductName") + ": " + products.getDouble("Price"));
                }
            }
            // Солодощів усього: 13
            // З них до 10:
            //   Teatime Chocolate Biscuits: 9.2
            //   Zaanse koeken: 9.5
            //   Sir Rodney's Scones: 10.0

            System.out.println();

            // === БЛОК 4. JoinRowSet: JOIN у пам'яті ===
            // Сценарій: категорії лежать в одному сервісі, товари — в іншому,
            // і зробити JOIN у базі не можна. Завантажуємо обидва набори й
            // з'єднуємо їх у Java за спільною колонкою CategoryID.

            try (CachedRowSet categories = factory.createCachedRowSet();
                 CachedRowSet products = factory.createCachedRowSet();
                 JoinRowSet joined = factory.createJoinRowSet()) {

                configure(categories);
                categories.setCommand("SELECT CategoryID, CategoryName FROM Categories");
                categories.execute();

                configure(products);
                products.setCommand("SELECT ProductName, CategoryID FROM Products WHERE SupplierID = 1");
                products.execute();

                joined.addRowSet(categories, "CategoryID");
                joined.addRowSet(products, "CategoryID");

                while (joined.next()) {
                    System.out.println(joined.getString("ProductName") + " — " + joined.getString("CategoryName"));
                }
            }
            // Aniseed Syrup — Condiments
            // Chang — Beverages
            // Chais — Beverages

            System.out.println();

            // === БЛОК 5. JdbcRowSet: «підключений» RowSet ===
            // Сценарій: потрібен звичайний ResultSet, але у вигляді JavaBean:
            // налаштовується сетерами, сам відкриває з'єднання і за
            // замовчуванням уміє гортати в обидва боки. З'єднання він тримає
            // відкритим, поки його не закриють.

            try (JdbcRowSet employees = factory.createJdbcRowSet()) {
                configure(employees);
                employees.setCommand("""
                        SELECT FirstName, LastName
                        FROM Employees
                        ORDER BY BirthDate
                        """);
                employees.execute();

                employees.last();
                System.out.println("Наймолодший:  " + employees.getString("FirstName") + " " + employees.getString("LastName"));
                employees.first();
                System.out.println("Найстарший:   " + employees.getString("FirstName") + " " + employees.getString("LastName"));
            }
            // Наймолодший:  Anne Dodsworth
            // Найстарший:   Adam West

            System.out.println();

            // === БЛОК 6. WebRowSet: дані в XML ===
            // Сценарій: треба передати вибірку іншій системі, яка приймає XML.
            // WebRowSet записує в XML і дані, і опис колонок.

            try (WebRowSet shippers = factory.createWebRowSet()) {
                configure(shippers);
                shippers.setCommand("SELECT ShipperID, ShipperName FROM Shippers ORDER BY ShipperID");
                shippers.execute();

                StringWriter xml = new StringWriter();
                shippers.writeXml(xml);

                // Повний XML довгий — показуємо лише частину з даними
                String text = xml.toString();
                String data = text.substring(text.indexOf("<data>"), text.indexOf("</data>") + "</data>".length());
                System.out.println("Довжина XML: " + text.length() + " символів, розділ <data>:");
                data.lines().limit(6).forEach(System.out::println);
            }
            // Довжина XML: 3258 символів, розділ <data>:
            // <data>
            //     <currentRow>
            //       <columnValue>1</columnValue>
            //       <columnValue>Speedy Express</columnValue>
            //     </currentRow>
            //     <currentRow>

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Параметри підключення для RowSet — з DbConfig. */
    private static void configure(RowSet rowSet) throws SQLException {
        rowSet.setUrl(DbConfig.URL);
        rowSet.setUsername(DbConfig.USER);
        rowSet.setPassword(DbConfig.PASSWORD);
    }

    /**
     * Фільтр для FilteredRowSet: пропускає товари з ціною не більше заданої.
     * Перший метод evaluate() перевіряє поточний рядок під час навігації,
     * два інші — значення, яке намагаються записати в RowSet.
     */
    private record PriceAtMost(double maxPrice) implements Predicate {

        @Override
        public boolean evaluate(RowSet rowSet) {
            try {
                return rowSet.getDouble("Price") <= maxPrice;
            } catch (SQLException e) {
                return false;
            }
        }

        @Override
        public boolean evaluate(Object value, int column) {
            return true;
        }

        @Override
        public boolean evaluate(Object value, String columnName) {
            return !"Price".equalsIgnoreCase(columnName) || ((Number) value).doubleValue() <= maxPrice;
        }
    }
}
