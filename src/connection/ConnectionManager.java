package connection;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Manages JDBC connections to Apache Derby embedded database.
 * Implements singleton pattern for connection reuse.
 */
public class ConnectionManager {
    private static final String DB_URL = "jdbc:derby:lab10db;create=true";
    private static final String SHUTDOWN_URL = "jdbc:derby:lab10db;shutdown=true";
    private static ConnectionManager instance;
    private Connection connection;

    private ConnectionManager() {}

    /** Returns singleton instance of ConnectionManager. */
    public static synchronized ConnectionManager getInstance() {
        if (instance == null) instance = new ConnectionManager();
        return instance;
    }

    /** Opens and returns a JDBC connection to Derby. */
    public Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection(DB_URL);
            System.out.println("[DB] Connected to Derby: " + DB_URL);
        }
        return connection;
    }

    /** Shuts down Derby embedded engine cleanly. */
    public void shutdown() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
            DriverManager.getConnection(SHUTDOWN_URL);
        } catch (SQLException e) {
            // Derby always throws SQLException on successful shutdown (errorCode 45000)
            if (e.getErrorCode() == 45000) {
                System.out.println("[DB] Derby shut down successfully.");
            } else {
                System.err.println("[DB] Shutdown error: " + e.getMessage());
            }
        }
    }
}
