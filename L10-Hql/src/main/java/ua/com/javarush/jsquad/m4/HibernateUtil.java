package ua.com.javarush.jsquad.m4;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import ua.com.javarush.jsquad.m4.entity.Customer;
import ua.com.javarush.jsquad.m4.entity.Employee;
import ua.com.javarush.jsquad.m4.entity.Order;
import ua.com.javarush.jsquad.m4.entity.Product;

import java.net.ConnectException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Допоміжний клас модуля: спільна {@code SessionFactory}, тихіші логи Hibernate
 * і зрозумілі повідомлення про помилки.
 * <p>
 * Параметри підключення лежать не тут, а в {@code hibernate.properties} —
 * Hibernate читає його сам.
 */
public final class HibernateUtil {

    // Без окремої бібліотеки логування Hibernate пише в java.util.logging,
    // і на кожен запуск видає десяток INFO-рядків. Лишаємо тільки WARNING і вище,
    // щоб у консолі було видно SQL (hibernate.show_sql друкує його напряму в System.out).
    // Посилання тримаємо в полі: JUL зберігає логери через слабкі посилання.
    private static final Logger HIBERNATE_LOG = Logger.getLogger("org.hibernate");

    // Коли БД не запущена, Hibernate ще до нашого explain() друкує WARN зі стектрейсом
    // («Could not obtain connection to query JDBC database metadata»). Причину ми
    // пояснимо самі, тож для цього логера лишаємо тільки SEVERE.
    private static final Logger JDBC_ENV_LOG =
            Logger.getLogger("org.hibernate.orm.jdbc");

    static {
        HIBERNATE_LOG.setLevel(Level.WARNING);
        JDBC_ENV_LOG.setLevel(Level.SEVERE);
    }

    private HibernateUtil() {
    }

    /** Викликати першим рядком у main, щоб приглушити логи до створення SessionFactory. */
    public static void quietLogs() {
        // Робота — у статичному блоці вище; метод лише гарантує, що клас завантажено
    }

    /**
     * Створює {@code SessionFactory} з усіма Entity модуля.
     * <p>
     * Налаштування в лекції 9 розбирали детально, тут вони не тема —
     * тому реєстрацію класів винесено в одне місце. Закривати фабрику —
     * справа того, хто її створив (try-with-resources у {@code main}).
     */
    public static SessionFactory newSessionFactory() {
        return new Configuration()
                .addAnnotatedClass(Employee.class)
                .addAnnotatedClass(Customer.class)
                .addAnnotatedClass(Order.class)
                .addAnnotatedClass(Product.class)
                .buildSessionFactory();
    }

    /**
     * Пояснює помилку людською мовою, щоб приклад не падав зі стектрейсом.
     * <p>
     * Hibernate загортає помилку з'єднання в кілька шарів власних винятків,
     * тому шукаємо причину по всьому ланцюжку {@code getCause()}.
     */
    public static void explain(Exception e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            boolean connectionRefused = t instanceof ConnectException;
            boolean connectionState = t instanceof SQLException sql
                    && sql.getSQLState() != null && sql.getSQLState().startsWith("08");

            if (connectionRefused || connectionState) {
                System.out.println("БД недоступна — запустіть: cd w3 && docker compose up -d");
                System.out.println("Деталі: " + firstLine(t.getMessage()));
                return;
            }
        }

        System.out.println("Помилка Hibernate: " + e.getClass().getSimpleName());
        System.out.println(firstLine(e.getMessage()));
    }

    /** Повідомлення бувають на кілька рядків — для консолі досить першого. */
    public static String firstLine(String message) {
        if (message == null) {
            return "";
        }
        return message.lines().findFirst().orElse("");
    }
}
