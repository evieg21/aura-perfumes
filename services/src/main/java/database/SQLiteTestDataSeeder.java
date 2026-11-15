package database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public final class SQLiteTestDataSeeder {

    private SQLiteTestDataSeeder() {
        // Utility class
    }

    public static void seed() throws SQLException {

        LocalDate date = LocalDate.now().plusDays(1);

        try (Connection connection = SQLiteConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                String[][] associates = {
                    {"11111111-1111-1111-1111-111111111111", "Emma"},
                    {"22222222-2222-2222-2222-222222222222", "Lucas"}
                };

                String insertAssociate = """
                    INSERT OR IGNORE INTO sales_associates (id, name)
                    VALUES (?, ?)
                    """;

                try (PreparedStatement statement =
                        connection.prepareStatement(insertAssociate)) {

                    for (String[] associate : associates) {
                        statement.setString(1, associate[0]);
                        statement.setString(2, associate[1]);
                        statement.executeUpdate();
                    }
                }

                String insertSlot = """
                    INSERT OR IGNORE INTO consultation_slots
                        (id, associate_id, start_time, duration_minutes)
                    VALUES (?, ?, ?, 30)
                    """;

                try (PreparedStatement statement =
                        connection.prepareStatement(insertSlot)) {

                    for (String[] associate : associates) {

                        for (int hour = 10; hour <= 11; hour++) {
                            for (int minute = 0; minute <= 30; minute += 30) {

                                LocalDateTime startTime =
                                        date.atTime(hour, minute);

                                String slotKey =
                                        associate[0] + "|" + startTime;

                                UUID slotId = UUID.nameUUIDFromBytes(
                                        slotKey.getBytes(
                                            java.nio.charset.StandardCharsets.UTF_8
                                        )
                                );

                                statement.setString(1, slotId.toString());
                                statement.setString(2, associate[0]);
                                statement.setString(3, startTime.toString());
                                statement.executeUpdate();
                            }
                        }
                    }
                }

                connection.commit();

            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        }

        System.out.println("Test associates and slots initialized.");
        System.out.println("Consultation date: " + date);
    }
}

