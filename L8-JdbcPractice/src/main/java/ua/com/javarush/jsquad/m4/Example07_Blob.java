package ua.com.javarush.jsquad.m4;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Blob;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HexFormat;

/**
 * Лекція #8 «JDBC на практиці».
 * <p>
 * Тема: <b>BLOB</b> — зберігання двійкових даних (файлів) у базі.
 * <p>
 * BLOB (Binary Large Object) — SQL-тип для масиву байтів: картинка, PDF, архів.
 * У MySQL є чотири розміри: {@code TINYBLOB} (255 Б), {@code BLOB} (64 КБ),
 * {@code MEDIUMBLOB} (16 МБ), {@code LONGBLOB} (4 ГБ). У JDBC йому відповідає
 * інтерфейс {@code java.sql.Blob}, а записувати й читати дані можна двома
 * способами — масивом байтів або потоком ({@code InputStream}).
 * <p>
 * Синтаксис:
 * <pre>{@code
 * // Запис
 * statement.setBytes(1, bytes);                        // масив байтів
 * statement.setBinaryStream(1, inputStream, length);   // потік (файл, завантаження)
 * statement.setBlob(1, blob);                          // готовий об'єкт Blob
 *
 * // Читання
 * byte[] bytes = results.getBytes("content");
 * InputStream in = results.getBinaryStream("content");
 * Blob blob = results.getBlob("content");
 * long size = blob.length();
 * byte[] head = blob.getBytes(1, 8);                   // позиції в Blob — з 1
 * }</pre>
 * Для великого тексту є такий самий тип CLOB ({@code TEXT} у MySQL,
 * {@code java.sql.Clob} у JDBC, методи {@code setCharacterStream()} /
 * {@code getCharacterStream()}).
 * <p>
 * Аналогія з життя: камера схову на вокзалі. Сховищу байдуже, що в сумці, — воно
 * зберігає її цілою й віддає назад так само цілою. Здати сумку можна з рук
 * (масив байтів) або привезти на візку частинами (потік).
 * <p>
 * Реальне застосування: аватарки, скани документів, підписані PDF-договори,
 * невеликі вкладення. Великі файли на практиці частіше зберігають у файловому
 * сховищі (диск, S3), а в базі лишають шлях і метадані: так база не роздувається,
 * а бекапи робляться швидше.
 * <p>
 * Приклад працює на власній таблиці {@code l8_file}: сам створює і видаляє.
 * «Файли» імітуються масивами байтів — без читання з диска.
 */
public class Example07_Blob {

    public static void main(String[] args) {

        try (Connection connection = DriverManager.getConnection(
                DbConfig.URL, DbConfig.USER, DbConfig.PASSWORD);
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("DROP TABLE IF EXISTS l8_file");
            statement.executeUpdate("""
                    CREATE TABLE l8_file (
                        id      INT PRIMARY KEY AUTO_INCREMENT,
                        name    VARCHAR(100) NOT NULL,
                        content MEDIUMBLOB NOT NULL
                    )
                    """);

            try {
                String insert = "INSERT INTO l8_file (name, content) VALUES (?, ?)";

                // === БЛОК 1. Запис масивом байтів: setBytes() ===
                // Сценарій: користувач завантажив маленьку аватарку. Файл уже
                // в пам'яті як byte[] — кладемо його в базу цілим.
                // Імітуємо PNG: файл починається з 8-байтової «сигнатури» формату.

                byte[] avatar = new byte[2_048];
                byte[] pngSignature = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
                System.arraycopy(pngSignature, 0, avatar, 0, pngSignature.length);
                for (int i = pngSignature.length; i < avatar.length; i++) {
                    avatar[i] = (byte) (i * 31);
                }

                try (PreparedStatement save = connection.prepareStatement(insert)) {
                    save.setString(1, "avatar.png");
                    save.setBytes(2, avatar);
                    System.out.println("avatar.png збережено, рядків: " + save.executeUpdate());
                }
                // avatar.png збережено, рядків: 1

                System.out.println();

                // === БЛОК 2. Запис потоком: setBinaryStream() ===
                // Сценарій: сервер приймає файл з форми завантаження як InputStream.
                // Не читаємо його в пам'ять повністю — передаємо потік драйверу.
                // Тут потік імітує ByteArrayInputStream з текстом договору.

                byte[] contractBytes = "Договір №42. Сторони домовилися про постачання 100 коробок чаю."
                        .getBytes(StandardCharsets.UTF_8);

                try (PreparedStatement save = connection.prepareStatement(insert);
                     InputStream upload = new ByteArrayInputStream(contractBytes)) {

                    save.setString(1, "contract.txt");
                    save.setBinaryStream(2, upload, contractBytes.length);
                    System.out.println("contract.txt збережено, рядків: " + save.executeUpdate());
                }
                // contract.txt збережено, рядків: 1

                System.out.println();

                // === БЛОК 3. Запис через об'єкт Blob: createBlob() + setBlob() ===
                // Сценарій: файл збирається частинами (наприклад, звіт пишемо
                // рядок за рядком). Blob можна заповнювати поступово, вказуючи
                // позицію, з якої писати. Позиції в Blob рахуються з 1.

                Blob report = connection.createBlob();
                try {
                    byte[] header = "Звіт за грудень\n".getBytes(StandardCharsets.UTF_8);
                    byte[] body = "Продано: 1250 одиниць\n".getBytes(StandardCharsets.UTF_8);

                    report.setBytes(1, header);
                    report.setBytes(header.length + 1, body);

                    try (PreparedStatement save = connection.prepareStatement(insert)) {
                        save.setString(1, "report.txt");
                        save.setBlob(2, report);
                        System.out.println("report.txt збережено, рядків: " + save.executeUpdate());
                    }
                } finally {
                    report.free();   // звільнити ресурси Blob, коли він більше не потрібен
                }
                // report.txt збережено, рядків: 1

                System.out.println();

                // === БЛОК 4. Розмір файлів без завантаження вмісту ===
                // Сценарій: сторінка «Мої файли» показує список з розмірами.
                // Тягнути з бази мегабайти, щоб показати число, не треба —
                // LENGTH() рахує розмір прямо на сервері.

                String list = """
                        SELECT id, name, LENGTH(content) AS size
                        FROM l8_file
                        ORDER BY id
                        """;

                try (ResultSet results = statement.executeQuery(list)) {
                    while (results.next()) {
                        System.out.println(results.getInt("id") + ". " + results.getString("name")
                                + " — " + results.getLong("size") + " байт");
                    }
                }
                // 1. avatar.png — 2048 байт
                // 2. contract.txt — 112 байт
                // 3. report.txt — 65 байт

                System.out.println();

                // === БЛОК 5. Читання: getBytes(), getBlob(), getBinaryStream() ===
                // Сценарій: користувач завантажує файли назад. Перевіряємо, що
                // з бази повернулися ті самі байти, які ми туди поклали.

                String select = "SELECT content FROM l8_file WHERE name = ?";

                try (PreparedStatement load = connection.prepareStatement(select)) {

                    // 5.1. Увесь вміст масивом байтів
                    load.setString(1, "avatar.png");
                    try (ResultSet results = load.executeQuery()) {
                        results.next();
                        byte[] loaded = results.getBytes("content");
                        System.out.println("avatar.png не змінився: " + Arrays.equals(avatar, loaded));
                    }

                    // 5.2. Об'єкт Blob: розмір і перші байти, не читаючи весь файл.
                    // Так за сигнатурою визначають справжній формат файлу.
                    load.setString(1, "avatar.png");
                    try (ResultSet results = load.executeQuery()) {
                        results.next();
                        Blob blob = results.getBlob("content");
                        byte[] head = blob.getBytes(1, 8);
                        System.out.println("Розмір: " + blob.length() + ", перші 8 байт: "
                                + HexFormat.ofDelimiter(" ").formatHex(head));
                    }

                    // 5.3. Потоком — як віддають файл у відповідь HTTP-запиту
                    load.setString(1, "contract.txt");
                    try (ResultSet results = load.executeQuery()) {
                        results.next();
                        try (InputStream in = results.getBinaryStream("content")) {
                            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                            System.out.println("contract.txt: " + text);
                        }
                    }
                }
                // avatar.png не змінився: true
                // Розмір: 2048, перші 8 байт: 89 50 4e 47 0d 0a 1a 0a
                // contract.txt: Договір №42. Сторони домовилися про постачання 100 коробок чаю.

                System.out.println();

                // === БЛОК 6. Файл більший за колонку ===
                // Сценарій: хтось завантажив файл на 20 МБ, а колонка MEDIUMBLOB
                // вміщує лише 16 МБ. Сервер відмовляє — розмір перевіряють заздалегідь.

                byte[] tooBig = new byte[20 * 1024 * 1024];
                try (PreparedStatement save = connection.prepareStatement(insert)) {
                    save.setString(1, "video.mp4");
                    save.setBytes(2, tooBig);
                    save.executeUpdate();
                } catch (SQLException e) {
                    System.out.println(e.getClass().getSimpleName() + ": " + DbConfig.firstLine(e.getMessage()));
                }
                // MysqlDataTruncation: Data truncation: Data too long for column 'content' at row 1

            } finally {
                statement.executeUpdate("DROP TABLE IF EXISTS l8_file");
            }

        } catch (SQLException e) {
            DbConfig.explain(e);
        } catch (IOException e) {
            System.out.println("Помилка читання потоку: " + e.getMessage());
        }
    }
}
