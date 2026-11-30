package ua.com.javarush.jsquad.m4;

import java.sql.SQLException;

/**
 * Параметри підключення до навчальної БД — в одному місці для всього модуля.
 *
 * Значення збігаються з w3/docker-compose.yml. Якщо зміните порт чи пароль там —
 * змініть і тут, решту прикладів чіпати не доведеться.
 *
 * Запуск БД:
 *   cd w3 && docker compose up -d
 */
public final class DbConfig {

    public static final String URL = "jdbc:mysql://localhost:3306/w3schools";
    public static final String USER = "w3";
    public static final String PASSWORD = "w3";

    private DbConfig() {
    }

    /**
     * Пояснює помилку людською мовою, щоб приклад не падав зі стектрейсом.
     *
     * SQLState, що починається з "08", — це клас помилок з'єднання:
     * сервер не запущений, не той хост або порт.
     */
    public static void explain(SQLException e) {
        String sqlState = e.getSQLState();

        if (sqlState != null && sqlState.startsWith("08")) {
            System.out.println("БД недоступна — запустіть: cd w3 && docker compose up -d");
            System.out.println("Деталі: " + firstLine(e.getMessage()));
            return;
        }

        System.out.println("Помилка SQL: " + e.getMessage());
        System.out.println("SQLState: " + sqlState + ", код MySQL: " + e.getErrorCode());
    }

    /** Повідомлення драйвера бувають на кілька рядків — для консолі досить першого. */
    public static String firstLine(String message) {
        if (message == null) {
            return "";
        }
        return message.lines().findFirst().orElse("");
    }
}
