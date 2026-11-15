package database;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class SQLiteDatabaseInitializer {

    private SQLiteDatabaseInitializer() {
        // Utility class
    }

    public static void initialize() throws SQLException {

        try (Connection connection = SQLiteConnection.getConnection();
             Statement statement = connection.createStatement()) {

            // Store sales associates
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS sales_associates (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL
                )
                """);

            // Store consultation slots
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS consultation_slots (
                    id TEXT PRIMARY KEY,
                    associate_id TEXT NOT NULL,
                    start_time TEXT NOT NULL,
                    duration_minutes INTEGER NOT NULL DEFAULT 30
                        CHECK (duration_minutes = 30),
                    FOREIGN KEY (associate_id)
                        REFERENCES sales_associates(id),
                    UNIQUE (associate_id, start_time)
                )
                """);

            // Store confirmed consultation bookings
            statement.executeUpdate("""
                CREATE TABLE IF NOT EXISTS scent_consultations (
                    id TEXT PRIMARY KEY,
                    customer_name TEXT NOT NULL,
                    customer_email TEXT NOT NULL,
                    fragrance_preferences TEXT,
                    slot_id TEXT NOT NULL UNIQUE,
                    status TEXT NOT NULL DEFAULT 'CONFIRMED'
                        CHECK (status = 'CONFIRMED'),
                    FOREIGN KEY (slot_id)
                        REFERENCES consultation_slots(id)
                )
                """);
        }
    }
}

