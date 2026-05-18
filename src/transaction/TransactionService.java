package transaction;

import connection.ConnectionManager;
import java.sql.*;

/**
 * Handles all transactional database operations.
 * Demonstrates explicit commit/rollback and Savepoints.
 */
public class TransactionService {

    /**
     * Processes a book loan with full ACID transaction control.
     * Steps: verify availability → update book → savepoint → insert loan → update member count
     * Rollback to savepoint on failure; full rollback on critical failure.
     *
     * @param bookId   ID of the book to loan
     * @param memberId ID of the member borrowing
     * @param daysLoan Number of days for the loan
     * @return true if successful
     */
    public boolean processLoan(int bookId, int memberId, int daysLoan) {
        Connection conn = null;
        Savepoint savepoint = null;
        try {
            conn = ConnectionManager.getInstance().getConnection();
            conn.setAutoCommit(false); // BEGIN TRANSACTION

            // Step 1: Verify book is available
            boolean available;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT available FROM Books WHERE book_id=?")) {
                ps.setInt(1, bookId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Book not found: " + bookId);
                    available = rs.getBoolean("available");
                }
            }
            if (!available) {
                System.out.println("[TXN] Book " + bookId + " is not available.");
                conn.rollback();
                conn.setAutoCommit(true);
                return false;
            }

            // Step 2: Mark book as unavailable
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Books SET available=FALSE WHERE book_id=?")) {
                ps.setInt(1, bookId);
                ps.executeUpdate();
            }

            // Step 3: Create savepoint before inserting loan record
            savepoint = conn.setSavepoint("BEFORE_LOAN_INSERT");

            // Step 4: Insert loan record
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO Loans(member_id, book_id, loan_date, return_date) VALUES(?,?,?,?)")) {
                ps.setInt(1, memberId);
                ps.setInt(2, bookId);
                Date today = new Date(System.currentTimeMillis());
                Date due   = new Date(System.currentTimeMillis() + (long) daysLoan * 86400000L);
                ps.setDate(3, today);
                ps.setDate(4, due);
                ps.executeUpdate();
            }

            // Step 5: Increment member's active loan count
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Members SET active_loans=active_loans+1 WHERE member_id=?")) {
                ps.setInt(1, memberId);
                ps.executeUpdate();
            }

            conn.commit(); // COMMIT
            conn.setAutoCommit(true);
            System.out.println("[TXN] Loan processed and committed successfully.");
            return true;

        } catch (SQLException e) {
            System.err.println("[TXN] Error: " + e.getMessage());
            try {
                if (conn != null) {
                    if (savepoint != null) {
                        conn.rollback(savepoint); // Rollback to savepoint
                        System.out.println("[TXN] Rolled back to savepoint BEFORE_LOAN_INSERT.");
                        // Also rollback book availability update
                        conn.rollback();
                    } else {
                        conn.rollback(); // Full rollback
                    }
                    conn.setAutoCommit(true);
                    System.out.println("[TXN] Transaction rolled back.");
                }
            } catch (SQLException re) {
                System.err.println("[TXN] Rollback failed: " + re.getMessage());
            }
            return false;
        }
    }

    /**
     * Processes book return - updates loan return_date and restores availability.
     */
    public boolean returnBook(int loanId) {
        Connection conn = null;
        try {
            conn = ConnectionManager.getInstance().getConnection();
            conn.setAutoCommit(false);

            // Get book_id and member_id for this loan
            int bookId = -1, memberId = -1;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT book_id, member_id, return_date FROM Loans WHERE loan_id=?")) {
                ps.setInt(1, loanId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new SQLException("Loan not found: " + loanId);
                    if (rs.getDate("return_date") != null) {
                        System.out.println("[TXN] Book already returned for loan " + loanId);
                        conn.rollback(); conn.setAutoCommit(true); return false;
                    }
                    bookId   = rs.getInt("book_id");
                    memberId = rs.getInt("member_id");
                }
            }

            // Mark book as available
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Books SET available=TRUE WHERE book_id=?")) {
                ps.setInt(1, bookId); ps.executeUpdate();
            }

            // Set return date
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Loans SET return_date=? WHERE loan_id=?")) {
                ps.setDate(1, new Date(System.currentTimeMillis()));
                ps.setInt(2, loanId); ps.executeUpdate();
            }

            // Decrement member active_loans
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Members SET active_loans=active_loans-1 WHERE member_id=? AND active_loans>0")) {
                ps.setInt(1, memberId); ps.executeUpdate();
            }

            conn.commit(); conn.setAutoCommit(true);
            System.out.println("[TXN] Book returned successfully.");
            return true;

        } catch (SQLException e) {
            System.err.println("[TXN] Return error: " + e.getMessage());
            try { if (conn != null) { conn.rollback(); conn.setAutoCommit(true); } }
            catch (SQLException re) { System.err.println("[TXN] Rollback failed: " + re.getMessage()); }
            return false;
        }
    }

    /**
     * Demonstrates forced rollback using a savepoint.
     * Used in benchmark/demo to show rollback behaviour.
     */
    public void demonstrateRollback(int bookId, int memberId) {
        Connection conn = null;
        try {
            conn = ConnectionManager.getInstance().getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Books SET available=FALSE WHERE book_id=?")) {
                ps.setInt(1, bookId); ps.executeUpdate();
            }

            Savepoint sp = conn.setSavepoint("DEMO_SAVEPOINT");

            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO Loans(member_id, book_id, loan_date) VALUES(?,?,?)")) {
                ps.setInt(1, memberId); ps.setInt(2, bookId);
                ps.setDate(3, new Date(System.currentTimeMillis()));
                ps.executeUpdate();
            }

            System.out.println("[TXN] Forcing rollback to savepoint for demonstration...");
            conn.rollback(sp);  // rollback just the insert
            conn.rollback();    // rollback the update too
            conn.setAutoCommit(true);
            System.out.println("[TXN] Savepoint rollback demonstrated. No changes committed.");

        } catch (SQLException e) {
            System.err.println("[TXN] Demonstrate rollback error: " + e.getMessage());
            try { if (conn != null) { conn.rollback(); conn.setAutoCommit(true); } }
            catch (SQLException re) { System.err.println("[TXN] Rollback failed: " + re.getMessage()); }
        }
    }
}
