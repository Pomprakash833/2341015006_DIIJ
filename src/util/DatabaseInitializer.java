package util;

import connection.ConnectionManager;
import java.sql.*;

/**
 * Creates schema (tables + indexes) and seeds sample data.
 * Idempotent: checks existence before creating.
 */
public class DatabaseInitializer {

    public static void initialize() {
        try (Connection conn = ConnectionManager.getInstance().getConnection()) {
            createTables(conn);
            createIndexes(conn);
            seedData(conn);
            System.out.println("[DB] Schema initialized successfully.");
        } catch (SQLException e) {
            System.err.println("[DB] Initialization error: " + e.getMessage());
        }
    }

    private static void createTables(Connection conn) throws SQLException {
        String[] ddl = {
            // Members table
            "CREATE TABLE Members (" +
            "  member_id INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY," +
            "  name VARCHAR(100) NOT NULL," +
            "  email VARCHAR(100) NOT NULL UNIQUE," +
            "  active_loans INT DEFAULT 0" +
            ")",
            // Books table
            "CREATE TABLE Books (" +
            "  book_id INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY," +
            "  title VARCHAR(200) NOT NULL," +
            "  author VARCHAR(100) NOT NULL," +
            "  isbn VARCHAR(20) NOT NULL UNIQUE," +
            "  available BOOLEAN DEFAULT TRUE" +
            ")",
            // Loans table
            "CREATE TABLE Loans (" +
            "  loan_id INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY," +
            "  member_id INT REFERENCES Members(member_id)," +
            "  book_id INT REFERENCES Books(book_id)," +
            "  loan_date DATE," +
            "  return_date DATE" +
            ")"
        };

        for (String sql : ddl) {
            try (Statement st = conn.createStatement()) {
                st.execute(sql);
            } catch (SQLException e) {
                // X0Y32 = table already exists in Derby
                if (!e.getSQLState().equals("X0Y32")) throw e;
            }
        }
    }

    private static void createIndexes(Connection conn) throws SQLException {
        String[] indexes = {
            "CREATE INDEX idx_books_isbn ON Books(isbn)",
            "CREATE INDEX idx_loans_member ON Loans(member_id)",
            "CREATE INDEX idx_loans_return ON Loans(return_date)"
        };
        for (String sql : indexes) {
            try (Statement st = conn.createStatement()) {
                st.execute(sql);
            } catch (SQLException e) {
                if (!e.getSQLState().equals("X0Y32")) throw e;
            }
        }
    }

    private static void seedData(Connection conn) throws SQLException {
        // Check if data already exists
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM Members")) {
            rs.next();
            if (rs.getInt(1) > 0) return; // Already seeded
        }

        // Insert sample members
        String memberSql = "INSERT INTO Members(name, email) VALUES(?,?)";
        try (PreparedStatement ps = conn.prepareStatement(memberSql)) {
            String[][] members = {
                {"Alice Johnson", "alice@library.com"},
                {"Bob Smith",     "bob@library.com"},
                {"Carol White",   "carol@library.com"}
            };
            for (String[] m : members) {
                ps.setString(1, m[0]); ps.setString(2, m[1]); ps.executeUpdate();
            }
        }

        // Insert sample books
        String bookSql = "INSERT INTO Books(title, author, isbn) VALUES(?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(bookSql)) {
            String[][] books = {
                {"Clean Code",           "Robert C. Martin", "978-0132350884"},
                {"The Pragmatic Programmer","David Thomas",  "978-0135957059"},
                {"Design Patterns",      "Gang of Four",     "978-0201633610"},
                {"Effective Java",       "Joshua Bloch",     "978-0134685991"},
                {"Refactoring",          "Martin Fowler",    "978-0134757599"}
            };
            for (String[] b : books) {
                ps.setString(1, b[0]); ps.setString(2, b[1]); ps.setString(3, b[2]);
                ps.executeUpdate();
            }
        }
        System.out.println("[DB] Sample data seeded (3 members, 5 books).");
    }
}
