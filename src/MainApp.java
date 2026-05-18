import benchmark.PerformanceEvaluator;
import business.BusinessLogic;
import connection.ConnectionManager;
import model.*;
import util.DatabaseInitializer;

import java.util.List;
import java.util.Scanner;

/**
 * Library Loan Management System - Main Entry Point
 * Menu-driven console application backed by Apache Derby (embedded JDBC).
 */
public class MainApp {

    private static final BusinessLogic biz = new BusinessLogic();
    private static final Scanner sc = new Scanner(System.in);

    public static void main(String[] args) {
        System.out.println("╔══════════════════════════════════════════╗");
        System.out.println("║   Library Loan Management System  v1.0   ║");
        System.out.println("╚══════════════════════════════════════════╝");

        // Initialize schema and seed data
        DatabaseInitializer.initialize();

        boolean running = true;
        while (running) {
            printMenu();
            int choice = readInt("Enter choice: ");
            switch (choice) {
                case 1  -> registerMember();
                case 2  -> addBook();
                case 3  -> processLoan();
                case 4  -> returnBook();
                case 5  -> viewActiveLoans();
                case 6  -> viewOverdueBooks();
                case 7  -> runBenchmarks();
                case 8  -> { running = false; shutdown(); }
                default -> System.out.println("[!] Invalid option. Please choose 1-8.");
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n┌─────────────────────────────────────┐");
        System.out.println("│  1. Register Member                 │");
        System.out.println("│  2. Add Book                        │");
        System.out.println("│  3. Process Loan                    │");
        System.out.println("│  4. Return Book                     │");
        System.out.println("│  5. View Active Loans               │");
        System.out.println("│  6. View Overdue Books              │");
        System.out.println("│  7. Run Performance Benchmarks      │");
        System.out.println("│  8. Exit                            │");
        System.out.println("└─────────────────────────────────────┘");
    }

    // ─────────────── Menu Actions ───────────────

    private static void registerMember() {
        System.out.println("\n── Register New Member ──");
        System.out.print("Name : "); String name  = sc.nextLine().trim();
        System.out.print("Email: "); String email = sc.nextLine().trim();
        if (name.isEmpty() || email.isEmpty()) { System.out.println("[!] Name and email required."); return; }
        biz.registerMember(name, email);
    }

    private static void addBook() {
        System.out.println("\n── Add New Book ──");
        System.out.print("Title : "); String title  = sc.nextLine().trim();
        System.out.print("Author: "); String author = sc.nextLine().trim();
        System.out.print("ISBN  : "); String isbn   = sc.nextLine().trim();
        if (title.isEmpty() || author.isEmpty() || isbn.isEmpty()) {
            System.out.println("[!] All fields required."); return;
        }
        biz.addBook(title, author, isbn);
    }

    private static void processLoan() {
        System.out.println("\n── Process Book Loan ──");
        listBooks();
        int bookId = readInt("Book ID   : ");
        listMembers();
        int memberId = readInt("Member ID : ");
        int days     = readInt("Loan days : ");

        System.out.println("\nOptions:");
        System.out.println("  1. Process loan normally");
        System.out.println("  2. Demonstrate savepoint rollback");
        int opt = readInt("Choose: ");

        if (opt == 2) {
            biz.demonstrateRollback(bookId, memberId);
        } else {
            biz.processLoan(bookId, memberId, days);
        }
    }

    private static void returnBook() {
        System.out.println("\n── Return Book ──");
        viewActiveLoans();
        int loanId = readInt("Loan ID to return: ");
        biz.returnBook(loanId);
    }

    private static void viewActiveLoans() {
        System.out.println("\n── Active Loans ──");
        List<Loan> loans = biz.getActiveLoans();
        if (loans.isEmpty()) {
            System.out.println("  (No active loans)");
        } else {
            loans.forEach(l -> System.out.println("  " + l));
        }
    }

    private static void viewOverdueBooks() {
        System.out.println("\n── Overdue Loans (>14 days) ──");
        List<Loan> loans = biz.getOverdueLoans();
        if (loans.isEmpty()) {
            System.out.println("  (No overdue loans)");
        } else {
            loans.forEach(l -> System.out.println("  " + l));
        }
    }

    private static void runBenchmarks() {
        System.out.println("\n[!] Starting benchmarks. This may take a moment...");
        new PerformanceEvaluator().runAll();
    }

    private static void shutdown() {
        System.out.println("\nShutting down...");
        sc.close();
        ConnectionManager.getInstance().shutdown();
        System.out.println("Goodbye!");
    }

    // ─────────────── Helpers ───────────────

    private static void listMembers() {
        System.out.println("  Members:");
        biz.getAllMembers().forEach(m -> System.out.println("    " + m));
    }

    private static void listBooks() {
        System.out.println("  Books:");
        biz.getAllBooks().forEach(b -> System.out.println("    " + b));
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = sc.nextLine().trim();
            try { return Integer.parseInt(line); }
            catch (NumberFormatException e) { System.out.println("[!] Please enter a number."); }
        }
    }
}

