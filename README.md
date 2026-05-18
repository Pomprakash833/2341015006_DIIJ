# 📚 Library Loan Management System

A Java console application for managing library book loans, built with **JDBC** and **Apache Derby** embedded database. Demonstrates layered architecture, ACID transaction management, savepoint-based rollback, and a built-in performance benchmarking suite.

---

## 📋 Table of Contents

- [Features](#-features)
- [Tech Stack](#-tech-stack)
- [Project Structure](#-project-structure)
- [Database Schema](#-database-schema)
- [Architecture](#-architecture)
- [Getting Started](#-getting-started)a
- [Running the Application](#-running-the-application)
- [Performance Benchmarks](#-performance-benchmarks)
- [Sample Output](#-sample-output)
- [Contributing](#-contributing)

---

## ✨ Features

- ✅ Register library members
- ✅ Add books to the catalog
- ✅ Process book loans with full ACID transaction control
- ✅ Return books with automatic availability update
- ✅ View all active (unreturned) loans
- ✅ View overdue loans (outstanding > 14 days)
- ✅ Built-in performance benchmark suite with CSV report export
- ✅ Auto-creates schema and seeds sample data on first run

---

## 🛠 Tech Stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 17+ | Core language |
| JDBC | — | Database connectivity |
| Apache Derby | 10.16.1.1 | Embedded relational database |
| Eclipse IDE | 2021+ | Recommended IDE |

> No Maven, Gradle, or Spring — pure Java and JDBC only.

---

## 📁 Project Structure

```
LibraryLoanSystem/
│
├── src/
│   ├── MainApp.java                          # CLI entry point & menu loop
│   │
│   ├── connection/
│   │   └── ConnectionManager.java            # Singleton JDBC connection + shutdown
│   │
│   ├── transaction/
│   │   └── TransactionService.java           # ACID transactions, savepoints, rollback
│   │
│   ├── business/
│   │   └── BusinessLogic.java                # CRUD operations via PreparedStatement
│   │
│   ├── benchmark/
│   │   └── PerformanceEvaluator.java         # 4 JDBC benchmark tests
│   │
│   ├── model/
│   │   ├── Member.java                       # Member POJO
│   │   ├── Book.java                         # Book POJO
│   │   └── Loan.java                         # Loan POJO
│   │
│   └── util/
│       └── DatabaseInitializer.java          # Schema creation + seed data
│
├── lib/
│   └── derby-10.16.1.1.jar                   # Apache Derby (download separately)
│
├── build_and_run.sh                          # Linux/macOS build & run script
├── build_and_run.bat                         # Windows build & run script
└── README.md
```

---

## 🗄 Database Schema

```sql
-- Members table
CREATE TABLE Members (
    member_id    INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    name         VARCHAR(100) NOT NULL,
    email        VARCHAR(100) NOT NULL UNIQUE,
    active_loans INT DEFAULT 0
);

-- Books table
CREATE TABLE Books (
    book_id   INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    title     VARCHAR(200) NOT NULL,
    author    VARCHAR(100) NOT NULL,
    isbn      VARCHAR(20)  NOT NULL UNIQUE,
    available BOOLEAN DEFAULT TRUE
);

-- Loans table
CREATE TABLE Loans (
    loan_id     INT PRIMARY KEY GENERATED ALWAYS AS IDENTITY,
    member_id   INT REFERENCES Members(member_id),
    book_id     INT REFERENCES Books(book_id),
    loan_date   DATE,
    return_date DATE
);
```

**Indexes:** `Books(isbn)` · `Loans(member_id)` · `Loans(return_date)`

**Seed data auto-loaded on first run:**
- Members: Alice Johnson, Bob Smith, Carol White
- Books: Clean Code, The Pragmatic Programmer, Design Patterns, Effective Java, Refactoring

---

## 🏗 Architecture

```
MainApp  (CLI / Menu)
    │
    └──▶  BusinessLogic          CRUD — PreparedStatement, try-with-resources
              │
              └──▶  TransactionService    ACID: autoCommit, Savepoint, rollback
                        │
                        └──▶  ConnectionManager   Singleton Derby connection

PerformanceEvaluator     (independent benchmark module)
DatabaseInitializer      (one-time DDL + seed, idempotent)
```

### Transaction Flow — `processLoan()`

```
setAutoCommit(false)
       │
       ├─▶ Verify book availability
       ├─▶ UPDATE book → available = FALSE
       ├─▶ setSavepoint("BEFORE_LOAN_INSERT")
       ├─▶ INSERT into Loans
       ├─▶ UPDATE member active_loans + 1
       │
       ├─▶ commit()       ← success path
       └─▶ rollback()     ← any failure (to savepoint or full rollback)
```

---

## 🚀 Getting Started

### Prerequisites

- Java JDK 17 or higher — [Download](https://adoptium.net/)
- Git — [Download](https://git-scm.com/)

### 1. Clone the Repository

```bash
git clone https://github.com/your-username/LibraryLoanSystem.git
cd LibraryLoanSystem
```

### 2. Download Apache Derby

The Derby JAR is not included in the repo. Download it into the `lib/` folder:

**Linux / macOS:**
```bash
curl -o lib/derby-10.16.1.1.jar \
  https://repo1.maven.org/maven2/org/apache/derby/derby/10.16.1.1/derby-10.16.1.1.jar
```

**Windows (PowerShell):**
```powershell
Invoke-WebRequest `
  -Uri "https://repo1.maven.org/maven2/org/apache/derby/derby/10.16.1.1/derby-10.16.1.1.jar" `
  -OutFile "lib\derby-10.16.1.1.jar"
```

Or download manually from [Maven Central](https://repo1.maven.org/maven2/org/apache/derby/derby/10.16.1.1/) and place it in `lib/`.

---

## ▶ Running the Application

### Option A — Build Scripts

**Linux / macOS:**
```bash
chmod +x build_and_run.sh
./build_and_run.sh
```

**Windows:**
```cmd
build_and_run.bat
```

### Option B — Manual Commands

```bash
# 1. Create output directory
mkdir out

# 2. Collect source files
find src -name "*.java" > sources.txt          # Linux/macOS
dir /s /b src\*.java > sources.txt             # Windows

# 3. Compile
javac -cp lib/derby-10.16.1.1.jar -d out @sources.txt

# 4. Run
java -cp "out:lib/derby-10.16.1.1.jar" MainApp      # Linux/macOS
java -cp "out;lib\derby-10.16.1.1.jar" MainApp      # Windows
```

### Option C — Eclipse IDE

1. **File → New → Java Project** → name it `LibraryLoanSystem`
2. Copy all `src/` files into the Eclipse project's `src/` folder
3. Create a `lib/` folder in the project, drop in the Derby JAR
4. Right-click the JAR → **Build Path → Add to Build Path**
5. Right-click `MainApp.java` → **Run As → Java Application**

> The `lab10db/` Derby database folder is created automatically on first run in your working directory. Delete it to reset all data.

---

## 📊 Performance Benchmarks

Run option **7** from the main menu to execute all four benchmark tests.

| # | Test | What it measures |
|---|------|-----------------|
| 1 | `executeUpdate()` vs `executeBatch()` | Cost of individual vs batched inserts |
| 2 | Full table scan vs indexed lookup | Impact of index on ISBN queries |
| 3 | `Statement` vs `PreparedStatement` | Pre-compilation overhead savings |
| 4 | Per-op commit vs batch commit | Cost of frequent disk flushes |

Each test runs **1 warm-up pass** (discarded) then **5 timed runs** of **100 operations** each.  
Results show average time (ms) and throughput (ops/sec).

**Example results:**

```
╔══════════════════════════════════════════════════════════════════╗
║                    BENCHMARK REPORT                              ║
╠════════════════════════════════════╦══════════╦════════════════╣
║ Test                               ║  Avg(ms) ║       Ops/sec  ║
╠════════════════════════════════════╬══════════╬════════════════╣
║ Single executeUpdate()             ║    48.72 ║           2053 ║
║ executeBatch()                     ║    12.14 ║           8237 ║
║ Full Table Scan (isbn LIKE)        ║     3.82 ║          26178 ║
║ Indexed Lookup (isbn =)            ║     0.91 ║         109890 ║
║ Statement (dynamic SQL)            ║    31.44 ║           3180 ║
║ PreparedStatement (pre-compiled)   ║     9.87 ║          10132 ║
║ Per-Op Commit (autoCommit=true)    ║    52.11 ║           1919 ║
║ Batch Commit (single commit)       ║    11.38 ║           8786 ║
╚════════════════════════════════════╩══════════╩════════════════╝
```

Results are also saved to `benchmark_report.csv` in the working directory.

---

## 🖥 Sample Output

```
╔══════════════════════════════════════════╗
║   Library Loan Management System  v1.0   ║
╚══════════════════════════════════════════╝
[DB] Connected to Derby: jdbc:derby:lab10db;create=true
[DB] Schema initialized successfully.
[DB] Sample data seeded (3 members, 5 books).

┌─────────────────────────────────────┐
│  1. Register Member                 │
│  2. Add Book                        │
│  3. Process Loan                    │
│  4. Return Book                     │
│  5. View Active Loans               │
│  6. View Overdue Books              │
│  7. Run Performance Benchmarks      │
│  8. Exit                            │
└─────────────────────────────────────┘
Enter choice: 3

── Process Book Loan ──
  Books:
    [1] 'Clean Code' by Robert C. Martin | ISBN:978-0132350884 | Available
    ...
Book ID   : 1
Member ID : 2
Loan days : 14
[TXN] Loan processed and committed successfully.

Enter choice: 5

── Active Loans ──
[BIZ] Active loans found: 1
  [1] 'Clean Code' -> Bob Smith | Loaned:2026-05-18 | Due:2026-06-01
```

---

## 🔄 Resetting the Database

To wipe all data and start fresh:

```bash
# Linux/macOS
rm -rf lab10db/

# Windows
rmdir /s /q lab10db
```

Restart the application — schema and seed data are recreated automatically.

---



---

## 📄 License

This project is open source and available under the [MIT License](LICENSE).
