package ua.com.javarush.jsquad.m4;

import com.mysql.cj.jdbc.MysqlDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingDeque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>Connection pool</b> — повторне використання з'єднань.
 * <p>
 * Відкрити з'єднання дорого: мережа, рукостискання TCP і TLS, перевірка логіна
 * й пароля, налаштування сесії. Пул відкриває кілька з'єднань заздалегідь і
 * роздає їх. Коли код «закриває» з'єднання, пул насправді його не закриває, а
 * забирає назад, щоб віддати наступному.
 * <p>
 * Синтаксис (з бібліотекою HikariCP — так пишуть у реальних проєктах):
 * <pre>{@code
 * HikariConfig config = new HikariConfig();
 * config.setJdbcUrl("jdbc:mysql://localhost:3306/w3schools");
 * config.setUsername("w3");
 * config.setPassword("w3");
 * config.setMaximumPoolSize(10);        // не більше 10 з'єднань
 * config.setConnectionTimeout(3_000);   // чекати вільне з'єднання не довше 3 с
 *
 * try (HikariDataSource pool = new HikariDataSource(config)) {   // HikariDataSource — це DataSource
 *     try (Connection connection = pool.getConnection()) {        // взяти з пулу
 *         ...
 *     }                                                            // close() — повернути в пул
 * }
 * }</pre>
 * Аналогія з життя: прокат самокатів. Не треба купувати самокат на кожну поїздку
 * і викидати після неї: береш вільний на стоянці, а після поїздки ставиш назад —
 * і на ньому поїде хтось інший. Якщо всі розібрані — чекаєш.
 * <p>
 * Реальне застосування: будь-який сервер, що працює з БД. Spring Boot за
 * замовчуванням підключає HikariCP; Hibernate теж бере з'єднання з пулу.
 * Найпопулярніші пули: HikariCP, Apache Commons DBCP, c3p0 (у лекції — «C3PO»).
 * <p>
 * Щоб не додавати залежностей, у прикладі є навчальний пул {@link SimplePool} на
 * {@code BlockingQueue} — він показує саму ідею. У реальному коді свій пул не пишуть:
 * справжній ще перевіряє «живість» з'єднань, перевідкриває розірвані, закриває
 * зайві після простою. Приклад тільки читає дані.
 */
public class Example10_ConnectionPool {

    public static void main(String[] args) {

        try {

            // === БЛОК 1. Скільки коштує нове з'єднання ===
            // Сценарій: сервер обробляє 50 запитів. Варіант «на кожен запит —
            // нове з'єднання» проти «одне з'єднання на всі запити».

            int requests = 50;
            String query = "SELECT COUNT(*) FROM Customers";

            long start = System.nanoTime();
            for (int i = 0; i < requests; i++) {
                try (Connection connection = DriverManager.getConnection(
                        DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
                     Statement statement = connection.createStatement();
                     ResultSet results = statement.executeQuery(query)) {
                    results.next();
                }
            }
            long newEachTime = (System.nanoTime() - start) / 1_000_000;

            start = System.nanoTime();
            try (Connection connection = DriverManager.getConnection(
                    DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
                 Statement statement = connection.createStatement()) {
                for (int i = 0; i < requests; i++) {
                    try (ResultSet results = statement.executeQuery(query)) {
                        results.next();
                    }
                }
            }
            long reused = (System.nanoTime() - start) / 1_000_000;

            System.out.println(requests + " запитів, нове з'єднання щоразу: " + newEachTime + " мс");
            System.out.println(requests + " запитів, одне з'єднання:        " + reused + " мс");
            // 50 запитів, нове з'єднання щоразу: 728 мс
            // 50 запитів, одне з'єднання:        44 мс

            System.out.println();

            // === БЛОК 2. Пул віддає те саме фізичне з'єднання ===
            // Сценарій: три послідовні запити користувачів. Кожен бере з'єднання
            // з пулу і «закриває» його. CONNECTION_ID() — номер сесії на сервері
            // MySQL: він однаковий, тобто з'єднання не перевідкривалося.

            try (SimplePool pool = new SimplePool(2)) {
                for (int request = 1; request <= 3; request++) {
                    try (SimplePool.Lease lease = pool.borrow(1, TimeUnit.SECONDS)) {
                        System.out.println("Запит " + request + " → з'єднання №" + connectionId(lease.connection()));
                    }
                }
            }
            // Запит 1 → з'єднання №87
            // Запит 2 → з'єднання №87
            // Запит 3 → з'єднання №87
            // (номер у вас буде інший — головне, що він не змінюється)

            System.out.println();

            // === БЛОК 3. Багато потоків — мало з'єднань ===
            // Сценарій: на сервер одночасно прийшло 12 запитів, а в пулі лише
            // 3 з'єднання. Потоки по черзі беруть і повертають з'єднання —
            // базі не доводиться тримати 12 сесій.

            try (SimplePool pool = new SimplePool(3);
                 ExecutorService executor = Executors.newFixedThreadPool(12)) {

                Set<Long> usedSessions = ConcurrentHashMap.newKeySet();
                List<Runnable> tasks = new ArrayList<>();

                for (int i = 0; i < 12; i++) {
                    tasks.add(() -> {
                        try (SimplePool.Lease lease = pool.borrow(5, TimeUnit.SECONDS);
                             Statement statement = lease.connection().createStatement()) {
                            usedSessions.add(connectionId(lease.connection()));
                            statement.execute("DO SLEEP(0.1)");   // імітація «довгого» запиту
                        } catch (SQLException e) {
                            System.out.println("Помилка в потоці: " + e.getMessage());
                        }
                    });
                }

                long begin = System.nanoTime();
                tasks.forEach(executor::submit);
                executor.shutdown();
                executor.awaitTermination(30, TimeUnit.SECONDS);
                long elapsed = (System.nanoTime() - begin) / 1_000_000;

                System.out.println("Запитів: 12, різних з'єднань: " + usedSessions.size()
                        + ", час: ~" + Math.round(elapsed / 100.0) * 100 + " мс");
            }
            // Запитів: 12, різних з'єднань: 3, час: ~400 мс
            // (12 запитів по 0,1 с на 3 з'єднаннях — чотири «хвилі» по 0,1 с)

            System.out.println();

            // === БЛОК 4. Пул вичерпано ===
            // Сценарій: код узяв з'єднання й «забув» його повернути (не закрив).
            // Пул з одного з'єднання порожній, наступний запит чекає секунду
            // і отримує помилку. Так само поводиться HikariCP з connectionTimeout.
            // Звідси правило: з'єднання з пулу — лише в try-with-resources.

            try (SimplePool pool = new SimplePool(1)) {
                SimplePool.Lease forgotten = pool.borrow(1, TimeUnit.SECONDS);   // не повернули

                try (SimplePool.Lease lease = pool.borrow(1, TimeUnit.SECONDS)) {
                    System.out.println("Отримали з'єднання №" + connectionId(lease.connection()));
                } catch (SQLException e) {
                    System.out.println(e.getMessage());
                }

                forgotten.close();
            }
            // Пул вичерпано: немає вільного з'єднання за 1000 мс

            System.out.println();

            // === БЛОК 5. DataSource — спільний інтерфейс для всіх пулів ===
            // Сценарій: код сервісу не має знати, звідки беруться з'єднання.
            // Він залежить від javax.sql.DataSource, а що підставити — простий
            // MysqlDataSource з драйвера, HikariDataSource чи пул сервера
            // застосунків, — вирішують у налаштуваннях.

            MysqlDataSource mysqlDataSource = new MysqlDataSource();
            mysqlDataSource.setUrl(DbConfig.URL);
            mysqlDataSource.setUser(DbConfig.USER);
            mysqlDataSource.setPassword(DbConfig.PASSWORD);

            System.out.println("Клієнтів у базі: " + countCustomers(mysqlDataSource));
            // Клієнтів у базі: 91
            //
            // MysqlDataSource сам не кешує з'єднання — щоразу відкриває нове.
            // Підставте замість нього HikariDataSource — countCustomers() не зміниться,
            // а з'єднання почнуть братися з пулу.

        } catch (SQLException e) {
            DbConfig.explain(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Код «сервісу»: знає лише про DataSource, а не про конкретний пул. */
    private static int countCustomers(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT COUNT(*) FROM Customers")) {
            results.next();
            return results.getInt(1);
        }
    }

    /** Номер сесії на сервері MySQL — у кожного фізичного з'єднання свій. */
    private static long connectionId(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet results = statement.executeQuery("SELECT CONNECTION_ID()")) {
            results.next();
            return results.getLong(1);
        }
    }

    /**
     * Навчальний пул з'єднань: фіксована кількість з'єднань у черзі.
     * <p>
     * {@code borrow()} забирає з'єднання з черги (або чекає, поки звільниться),
     * {@code Lease.close()} повертає його назад — на початок черги, щоб наступним
     * видати щойно використане з'єднання (так само робить HikariCP). {@code close()} самого пулу
     * закриває всі фізичні з'єднання.
     */
    static final class SimplePool implements AutoCloseable {

        private final BlockingDeque<Connection> idle = new LinkedBlockingDeque<>();
        private final List<Connection> all = new ArrayList<>();

        SimplePool(int size) throws SQLException {
            try {
                for (int i = 0; i < size; i++) {
                    Connection connection = DriverManager.getConnection(
                            DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
                    all.add(connection);
                    idle.add(connection);
                }
            } catch (SQLException e) {
                close();
                throw e;
            }
        }

        /** Взяти з'єднання; якщо вільних немає — чекати не довше timeout. */
        Lease borrow(long timeout, TimeUnit unit) throws SQLException {
            try {
                Connection connection = idle.pollFirst(timeout, unit);
                if (connection == null) {
                    throw new SQLException("Пул вичерпано: немає вільного з'єднання за "
                            + unit.toMillis(timeout) + " мс");
                }
                return new Lease(this, connection);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("Очікування з'єднання перервано", e);
            }
        }

        /** Повернути з'єднання в пул «чистим»: без незавершеної транзакції. */
        private void release(Connection connection) throws SQLException {
            if (!connection.getAutoCommit()) {
                connection.rollback();
                connection.setAutoCommit(true);
            }
            idle.addFirst(connection);
        }

        @Override
        public void close() throws SQLException {
            for (Connection connection : all) {
                connection.close();
            }
        }

        /** «Оренда» з'єднання: close() не закриває його, а повертає в пул. */
        record Lease(SimplePool pool, Connection connection) implements AutoCloseable {
            @Override
            public void close() throws SQLException {
                pool.release(connection);
            }
        }
    }
}
