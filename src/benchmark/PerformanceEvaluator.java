package benchmark;

import connection.ConnectionManager;
import java.io.*;
import java.sql.*;
import java.util.*;

/**
 * Benchmarks four key JDBC performance scenarios:
 *  1. executeUpdate() vs executeBatch()
 *  2. Full table scan vs indexed lookup
 *  3. Statement vs PreparedStatement
 *  4. Per-operation commit vs batch commit
 *
 * Each test: 1 warm-up pass + 5 timed runs → avg time + throughput.
 * Results printed as table and written to benchmark_report.csv.
 */
public class PerformanceEvaluator {

    private static final int RUNS       = 5;
    private static final int OPS        = 100;   // operations per run
    private static final String CSV_FILE = "benchmark_report.csv";

    /** Holds aggregated results for one benchmark. */
    private record BenchResult(String name, double avgMs, double throughput) {}

    public void runAll() {
        System.out.println("\n╔══════════════════════════════════════════════════╗");
        System.out.println("║        PERFORMANCE BENCHMARK SUITE               ║");
        System.out.println("╚══════════════════════════════════════════════════╝");

        List<BenchResult> results = new ArrayList<>();
        results.addAll(benchmarkBatch());
        results.addAll(benchmarkIndexedVsScan());
        results.addAll(benchmarkStatementVsPrepared());
        results.addAll(benchmarkCommitStrategies());

        printReport(results);
        writeCsvReport(results);
    }

    // ────────── TEST 1: executeUpdate vs executeBatch ──────────

    private List<BenchResult> benchmarkBatch() {
        System.out.println("\n[Benchmark 1] executeUpdate() vs executeBatch()");
        setupBenchTable();

        BenchResult single = timeIt("Single executeUpdate()", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection()) {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO BenchTable(val) VALUES(?)")) {
                    for (int i = 0; i < OPS; i++) {
                        ps.setInt(1, i);
                        ps.executeUpdate();
                    }
                }
                conn.commit(); conn.setAutoCommit(true);
                cleanBenchTable(conn);
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        BenchResult batch = timeIt("executeBatch()", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection()) {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO BenchTable(val) VALUES(?)")) {
                    for (int i = 0; i < OPS; i++) {
                        ps.setInt(1, i);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                conn.commit(); conn.setAutoCommit(true);
                cleanBenchTable(conn);
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        return List.of(single, batch);
    }

    // ────────── TEST 2: Full scan vs indexed lookup ──────────

    private List<BenchResult> benchmarkIndexedVsScan() {
        System.out.println("\n[Benchmark 2] Full Table Scan vs Indexed Lookup");

        BenchResult scan = timeIt("Full Table Scan (isbn LIKE)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT * FROM Books WHERE isbn LIKE ?")) {
                ps.setString(1, "%978%");
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()); }
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        BenchResult indexed = timeIt("Indexed Lookup (isbn =)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT * FROM Books WHERE isbn=?")) {
                ps.setString(1, "978-0132350884");
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()); }
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        return List.of(scan, indexed);
    }

    // ────────── TEST 3: Statement vs PreparedStatement ──────────

    private List<BenchResult> benchmarkStatementVsPrepared() {
        System.out.println("\n[Benchmark 3] Statement vs PreparedStatement");

        BenchResult stmt = timeIt("Statement (dynamic SQL)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection()) {
                for (int i = 0; i < OPS; i++) {
                    // Statement: no pre-compilation, SQL built dynamically (SQL injection risk!)
                    String sql = "SELECT * FROM Members WHERE member_id=" + (i % 3 + 1);
                    try (Statement st = conn.createStatement();
                         ResultSet rs = st.executeQuery(sql)) {
                        while (rs.next());
                    }
                }
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        BenchResult prep = timeIt("PreparedStatement (pre-compiled)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT * FROM Members WHERE member_id=?")) {
                for (int i = 0; i < OPS; i++) {
                    ps.setInt(1, i % 3 + 1);
                    try (ResultSet rs = ps.executeQuery()) { while (rs.next()); }
                }
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        return List.of(stmt, prep);
    }

    // ────────── TEST 4: Per-op commit vs batch commit ──────────

    private List<BenchResult> benchmarkCommitStrategies() {
        System.out.println("\n[Benchmark 4] Per-Operation Commit vs Batch Commit");
        setupBenchTable();

        BenchResult perOp = timeIt("Per-Op Commit (autoCommit=true)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection()) {
                conn.setAutoCommit(true); // Commit after every insert
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO BenchTable(val) VALUES(?)")) {
                    for (int i = 0; i < OPS; i++) {
                        ps.setInt(1, i); ps.executeUpdate();
                    }
                }
                cleanBenchTable(conn);
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        BenchResult batchCommit = timeIt("Batch Commit (single commit)", () -> {
            try (Connection conn = ConnectionManager.getInstance().getConnection()) {
                conn.setAutoCommit(false);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO BenchTable(val) VALUES(?)")) {
                    for (int i = 0; i < OPS; i++) {
                        ps.setInt(1, i); ps.addBatch();
                    }
                    ps.executeBatch();
                }
                conn.commit(); conn.setAutoCommit(true);
                cleanBenchTable(conn);
            } catch (SQLException e) { System.err.println(e.getMessage()); }
        });

        return List.of(perOp, batchCommit);
    }

    // ────────── Timing Harness ──────────

    /**
     * Runs one warm-up pass then RUNS timed passes.
     * Returns average time in ms and throughput in ops/sec.
     */
    private BenchResult timeIt(String name, Runnable task) {
        System.out.print("  Running: " + name + " ... ");
        task.run(); // warm-up (not measured)

        long[] times = new long[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            task.run();
            times[i] = System.nanoTime() - start;
        }

        double avgMs = Arrays.stream(times).average().orElse(0) / 1_000_000.0;
        double throughput = (OPS / (avgMs / 1000.0));
        System.out.printf("avg=%.2f ms  throughput=%.0f ops/sec%n", avgMs, throughput);
        return new BenchResult(name, avgMs, throughput);
    }

    // ────────── Helpers ──────────

    private void setupBenchTable() {
        try (Connection conn = ConnectionManager.getInstance().getConnection();
             Statement st = conn.createStatement()) {
            try { st.execute("CREATE TABLE BenchTable(id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, val INT)"); }
            catch (SQLException e) { if (!e.getSQLState().equals("X0Y32")) throw e; }
            st.execute("DELETE FROM BenchTable");
        } catch (SQLException e) { System.err.println("[Bench] Setup error: " + e.getMessage()); }
    }

    private void cleanBenchTable(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            st.execute("DELETE FROM BenchTable");
        }
    }

    // ────────── Reporting ──────────

    private void printReport(List<BenchResult> results) {
        System.out.println("\n╔══════════════════════════════════════════════════════════════════╗");
        System.out.println("║                    BENCHMARK REPORT                              ║");
        System.out.println("╠════════════════════════════════════╦══════════╦════════════════╣");
        System.out.printf( "║ %-34s ║ %8s ║ %14s ║%n", "Test", "Avg(ms)", "Ops/sec");
        System.out.println("╠════════════════════════════════════╬══════════╬════════════════╣");
        for (BenchResult r : results) {
            System.out.printf("║ %-34s ║ %8.2f ║ %14.0f ║%n", r.name(), r.avgMs(), r.throughput());
        }
        System.out.println("╚════════════════════════════════════╩══════════╩════════════════╝");
    }

    private void writeCsvReport(List<BenchResult> results) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(CSV_FILE))) {
            pw.println("Test,AvgTimeMs,ThroughputOpsPerSec,Runs,OpsPerRun");
            for (BenchResult r : results) {
                pw.printf("\"%s\",%.2f,%.0f,%d,%d%n",
                    r.name(), r.avgMs(), r.throughput(), RUNS, OPS);
            }
            System.out.println("\n[Bench] CSV report written to: " + CSV_FILE);
        } catch (IOException e) {
            System.err.println("[Bench] CSV write error: " + e.getMessage());
        }
    }
}
