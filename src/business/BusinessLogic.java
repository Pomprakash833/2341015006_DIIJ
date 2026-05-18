package business;

import connection.ConnectionManager;
import model.*;
import transaction.TransactionService;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Business logic layer - handles CRUD operations using PreparedStatements.
 * All queries use try-with-resources for connection/resource cleanup.
 *
 * FIX: getCleanConnection() resets autoCommit=true before every read query
 *      to guard against the shared singleton connection being left mid-transaction
 *      by TransactionService. Also fixed getOverdueLoans() date arithmetic for Derby.
 */
public class BusinessLogic {

    private final TransactionService txnService = new TransactionService();

    // ─────────────────────────── MEMBERS ────────────────────────────

    public boolean registerMember(String name, String email) {
        String sql = "INSERT INTO Members(name, email) VALUES(?,?)";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.executeUpdate();
            System.out.println("[BIZ] Member registered: " + name);
            return true;
        } catch (SQLException e) {
            System.err.println("[BIZ] Register member error: " + e.getMessage());
            return false;
        }
    }

    public List<Member> getAllMembers() {
        List<Member> list = new ArrayList<>();
        String sql = "SELECT * FROM Members ORDER BY member_id";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Member m = new Member();
                m.setMemberId(rs.getInt("member_id"));
                m.setName(rs.getString("name"));
                m.setEmail(rs.getString("email"));
                m.setActiveLoans(rs.getInt("active_loans"));
                list.add(m);
            }
        } catch (SQLException e) {
            System.err.println("[BIZ] Get members error: " + e.getMessage());
        }
        return list;
    }

    // ─────────────────────────── BOOKS ──────────────────────────────

    public boolean addBook(String title, String author, String isbn) {
        String sql = "INSERT INTO Books(title, author, isbn) VALUES(?,?,?)";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, author);
            ps.setString(3, isbn);
            ps.executeUpdate();
            System.out.println("[BIZ] Book added: " + title);
            return true;
        } catch (SQLException e) {
            System.err.println("[BIZ] Add book error: " + e.getMessage());
            return false;
        }
    }

    public List<Book> getAllBooks() {
        List<Book> list = new ArrayList<>();
        String sql = "SELECT * FROM Books ORDER BY book_id";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Book b = new Book();
                b.setBookId(rs.getInt("book_id"));
                b.setTitle(rs.getString("title"));
                b.setAuthor(rs.getString("author"));
                b.setIsbn(rs.getString("isbn"));
                b.setAvailable(rs.getBoolean("available"));
                list.add(b);
            }
        } catch (SQLException e) {
            System.err.println("[BIZ] Get books error: " + e.getMessage());
        }
        return list;
    }

    // ─────────────────────────── LOANS ──────────────────────────────

    /** Delegates loan processing to TransactionService for ACID guarantees. */
    public boolean processLoan(int bookId, int memberId, int days) {
        return txnService.processLoan(bookId, memberId, days);
    }

    /** Delegates return to TransactionService. */
    public boolean returnBook(int loanId) {
        return txnService.returnBook(loanId);
    }

    /** Demonstrates savepoint rollback. */
    public void demonstrateRollback(int bookId, int memberId) {
        txnService.demonstrateRollback(bookId, memberId);
    }

    /**
     * Returns all loans where the book has NOT yet been returned.
     * Active = return_date IS NULL (book still out with member).
     */
    public List<Loan> getActiveLoans() {
        List<Loan> list = new ArrayList<>();
        String sql = "SELECT l.loan_id, l.loan_date, l.return_date, " +
                     "m.name AS member_name, b.title AS book_title, " +
                     "l.member_id, l.book_id " +
                     "FROM Loans l " +
                     "JOIN Members m ON l.member_id = m.member_id " +
                     "JOIN Books   b ON l.book_id   = b.book_id " +
                     "WHERE l.return_date IS NULL " +
                     "ORDER BY l.loan_date";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapLoan(rs));
            }
            System.out.println("[BIZ] Active loans found: " + list.size());
        } catch (SQLException e) {
            System.err.println("[BIZ] Get active loans error: " + e.getMessage());
        }
        return list;
    }

    /**
     * Returns loans overdue by more than 14 days.
     * Uses Derby-compatible TIMESTAMPADD for date arithmetic.
     */
    public List<Loan> getOverdueLoans() {
        List<Loan> list = new ArrayList<>();
        String sql = "SELECT l.loan_id, l.loan_date, l.return_date, " +
                     "m.name AS member_name, b.title AS book_title, " +
                     "l.member_id, l.book_id " +
                     "FROM Loans l " +
                     "JOIN Members m ON l.member_id = m.member_id " +
                     "JOIN Books   b ON l.book_id   = b.book_id " +
                     "WHERE l.return_date IS NULL " +
                     "AND   CAST(l.loan_date AS TIMESTAMP) <= {fn TIMESTAMPADD(SQL_TSI_DAY, -14, CURRENT_TIMESTAMP)}" +
                     "ORDER BY l.loan_date";
        try (Connection conn = getCleanConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapLoan(rs));
            }
            System.out.println("[BIZ] Overdue loans found: " + list.size());
        } catch (SQLException e) {
            System.err.println("[BIZ] Get overdue loans error: " + e.getMessage());
        }
        return list;
    }

    /**
     * ROOT CAUSE FIX: Returns shared connection with autoCommit=true guaranteed.
     *
     * TransactionService sets autoCommit=false on the singleton connection.
     * If any exception escapes without restoring it, every subsequent SELECT
     * runs inside an open transaction and sees no committed data — causing
     * "No active loans" even when rows exist in the DB.
     *
     * Resetting here ensures all read queries see the latest committed state.
     */
    private Connection getCleanConnection() throws SQLException {
        Connection conn = ConnectionManager.getInstance().getConnection();
        if (!conn.getAutoCommit()) {
            conn.rollback();          // discard any uncommitted leftovers
            conn.setAutoCommit(true); // restore clean read state
        }
        return conn;
    }

    private Loan mapLoan(ResultSet rs) throws SQLException {
        Loan loan = new Loan();
        loan.setLoanId(rs.getInt("loan_id"));
        loan.setMemberId(rs.getInt("member_id"));
        loan.setBookId(rs.getInt("book_id"));
        loan.setLoanDate(rs.getDate("loan_date"));
        loan.setReturnDate(rs.getDate("return_date"));
        loan.setMemberName(rs.getString("member_name"));
        loan.setBookTitle(rs.getString("book_title"));
        return loan;
    }
}
