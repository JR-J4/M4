package ua.com.javarush.jsquad.m4;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Лекція #7 «JDBC».
 * <p>
 * Тема: <b>Поточний рядок ResultSet</b> — рухаємо покажчик уперед, назад і стрибками.
 * <p>
 * Усередині {@code ResultSet} є покажчик на поточний рядок. Спочатку він стоїть
 * ПЕРЕД першим рядком, після останнього {@code next()} — ПІСЛЯ останнього.
 * <pre>{@code
 * next()            перейти на наступний рядок
 * previous()        перейти на попередній рядок
 * absolute(n)       зробити поточним рядок n (n < 0 — рахувати з кінця)
 * relative(n)       посунутися на n рядків уперед (n < 0 — назад)
 * isBeforeFirst()   покажчик перед першим рядком?
 * isFirst()         поточний рядок перший?
 * isLast()          поточний рядок останній?
 * isAfterLast()     покажчик після останнього рядка?
 * getRow()          номер поточного рядка (0 — якщо покажчик поза рядками)
 * }</pre>
 * Синтаксис: звичайний {@code createStatement()} дає результат, який уміє тільки
 * {@code next()}. Щоб ходити назад і стрибати, тип результату треба замовити явно:
 * <pre>{@code
 * Statement statement = connection.createStatement(
 *         ResultSet.TYPE_SCROLL_INSENSITIVE,   // можна рухатися в будь-який бік
 *         ResultSet.CONCUR_READ_ONLY);         // тільки читаємо
 * }</pre>
 * Аналогія з життя: закладка в книжці. {@code next()} — перегорнути сторінку,
 * {@code previous()} — повернутися на одну назад, {@code absolute(50)} — одразу
 * відкрити 50-ту сторінку, {@code relative(-3)} — відгорнути три сторінки назад.
 * <p>
 * Реальне застосування: десктопні програми й термінали, де таблицю гортають
 * стрілками. У веб-застосунках так роблять рідко: щоб стрибати по результату,
 * драйвер завантажує всі рядки в пам'ять, тому сторінки там ріжуть ще в SQL —
 * через {@code LIMIT ... OFFSET ...}.
 */
public class Example03_ResultSetNavigation {

    private static final String PRODUCTS_SQL = """
            SELECT ProductID, ProductName
            FROM Products
            ORDER BY ProductID
            LIMIT 10
            """;

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD)) {

            try (Statement statement = connection.createStatement(
                    ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
                 ResultSet results = statement.executeQuery(PRODUCTS_SQL)) {

                // === БЛОК 1. Де стоїть покажчик на старті ===
                // Сценарій: продавець відкрив на терміналі каталог із 10 товарів.
                // Поки він не натиснув «далі», жоден товар не вибраний.

                System.out.println("Перед першим рядком: " + results.isBeforeFirst());
                System.out.println("Номер рядка:         " + results.getRow());
                // Перед першим рядком: true
                // Номер рядка:         0

                results.next();
                System.out.println("Після next() — перший рядок: " + results.isFirst());
                show(results);
                // Після next() — перший рядок: true
                // рядок 1: Chais

                System.out.println();

                // === БЛОК 2. Стрибки: absolute() і relative() ===
                // Сценарій: покупець каже «покажіть п'ятий товар», потім «а тепер
                // на два вище», потім «і ще на три нижче».

                results.absolute(5);
                show(results);
                // рядок 5: Chef Anton's Gumbo Mix

                results.relative(-2);
                show(results);
                // рядок 3: Aniseed Syrup

                results.relative(3);
                show(results);
                // рядок 6: Grandma's Boysenberry Spread

                // Від'ємний аргумент absolute() рахує з кінця: -1 — останній рядок.
                results.absolute(-1);
                show(results);
                System.out.println("Це останній рядок: " + results.isLast());
                // рядок 10: Ikura
                // Це останній рядок: true

                System.out.println();

                // === БЛОК 3. Вийшли за межі — винятку немає, є false ===
                // Сценарій: продавець тисне «далі» на останньому товарі.
                // Методи руху повертають boolean: true — стоїмо на рядку,
                // false — покажчик вийшов за межі результату.

                boolean moved = results.next();
                System.out.println("next() з останнього рядка: " + moved);
                System.out.println("Після останнього рядка:    " + results.isAfterLast());
                System.out.println("Номер рядка:               " + results.getRow());
                // next() з останнього рядка: false
                // Після останнього рядка:    true
                // Номер рядка:               0

                System.out.println("absolute(99): " + results.absolute(99));
                // absolute(99): false

                System.out.println();

                // === БЛОК 4. Читаємо результат задом наперед ===
                // Сценарій: показати три останні товари каталогу, починаючи з кінця.
                // Покажчик уже стоїть після останнього рядка — ідемо назад.

                int shown = 0;

                while (shown < 3 && results.previous()) {
                    show(results);
                    shown++;
                }
                // рядок 10: Ikura
                // рядок 9: Mishi Kobe Niku
                // рядок 8: Northwoods Cranberry Sauce

                System.out.println();

                // === БЛОК 5. Друга сторінка каталогу ===
                // Сценарій: на екран термінала влазить 3 товари. Сторінка 2 — це
                // рядки 4, 5, 6: стаємо на рядок 3 і тричі викликаємо next().

                int pageSize = 3;
                int page = 2;

                results.absolute((page - 1) * pageSize);

                for (int i = 0; i < pageSize && results.next(); i++) {
                    show(results);
                }
                // рядок 4: Chef Anton's Cajun Seasoning
                // рядок 5: Chef Anton's Gumbo Mix
                // рядок 6: Grandma's Boysenberry Spread
            }

            System.out.println();

            // === БЛОК 6. Звичайний ResultSet назад не ходить ===
            // Сценарій-класика: скопіювали previous() у код, де Statement створений
            // без параметрів. Такий результат має тип TYPE_FORWARD_ONLY — тільки вперед.

            try (Statement statement = connection.createStatement();
                 ResultSet results = statement.executeQuery(PRODUCTS_SQL)) {

                results.next();
                results.next();
                show(results);
                // рядок 2: Chang

                results.previous();

            } catch (SQLException e) {
                System.out.println("previous() не спрацював: " + e.getMessage());
                // previous() не спрацював: Operation not allowed for a result set of type ResultSet.TYPE_FORWARD_ONLY.
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        }
    }

    /** Друкує поточний рядок результату. */
    private static void show(ResultSet results) throws SQLException {
        System.out.println("рядок " + results.getRow() + ": " + results.getString("ProductName"));
    }
}
