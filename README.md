# Library Management System

A small management information system (MIS) for a library. It runs in the terminal, stores its data in
CSV files (or, as a bonus, in an embedded H2 database) and was built for the BIM2005 Computer Programming III
term project (Fall 2026).

## 1. What the program does

* Three connected entities: **Book**, **Member**, **Loan** (plus **Reservation** for the waiting list).
* Full CRUD (create, list, find, update, delete) for **books** and **members**.
* Core process: **borrow and return**, with these business rules
    1. a member can have at most **3** books on loan,
    2. the loan lasts **14 days**,
    3. a book on loan cannot be borrowed again and **cannot be deleted**,
    4. if people are waiting for a book, only the **first one in the waiting list** can borrow it.
* Search and filter: books by title, author, year and status; members by name and city; loans by member and status.
* Three reports built with streams: **overdue loans**, **most borrowed books**, **members per city**.
  Every report can be exported as CSV.
* All records are saved to files and read back at start-up. A background task saves automatically.
* Bad input never crashes the program: the user sees a clear message on stderr.

## 2. Build and run

Requirements: **Java 25**.

```
./mvnw clean package          # builds target/library.jar and runs the tests (Windows: .\mvnw.cmd clean package)
java -jar target/library.jar --data-dir ./data
java -jar target/library.jar --storage db --data-dir ./data     # bonus: H2 database instead of CSV files
java -jar target/library.jar --help
java -jar target/library.jar --version
```

| Option | Meaning |
|---|---|
| `--data-dir <dir>` | folder for the data files. Default: the environment variable `LIBRARY_DATA_DIR`, otherwise `./data` |
| `--storage file\|db` | CSV files (default) or embedded H2 database |
| `--autosave-seconds <n>` | auto-save interval for file storage (default 60) |
| `--help`, `--version` | print help / version and exit with code 0 |

Exit codes: `0` success, `1` runtime problem (for example the data folder cannot be created), `2` wrong usage.
Results are printed to **stdout**, errors to **stderr**.

## 3. Commands and example session

Type `help` inside the program to see every command.

| Command | What it does |
|---|---|
| `book add --title T --author A --year Y` | add a book |
| `book list [--title T] [--author A] [--year Y] [--status available\|onloan]` | list and filter books |
| `book find --id N` / `book update --id N [...]` / `book delete --id N` | show, change, delete |
| `member add --name N --email E [--city C]` | add a member |
| `member list [--name N] [--city C]` | list and filter members |
| `member find --id N` / `member update --id N [...]` / `member delete --id N` | show, change, delete |
| `loan borrow --book B --member M` | borrow a book (core process) |
| `loan return --loan L` | return a book |
| `loan list [--member M] [--status active\|returned\|overdue]` | list loans |
| `reserve add --book B --member M` / `reserve list --book B` | waiting list |
| `report overdue` / `report most-borrowed [--limit N]` / `report members-per-city` | reports |
| `report export --name overdue\|most-borrowed\|members-per-city --file out.csv` | export a report as CSV |
| `help`, `exit` | help and quit (data is saved on exit) |

```
$ java -jar target/library.jar --data-dir ./data
library> book add --title "Java for Beginners" --author "Jane Doe" --year 2024
Book 1 added.
library> member add --name "Alice Smith" --email alice@example.com --city Antalya
Member 1 added.
library> loan borrow --book 1 --member 1
Loan 1 created. Due date: 2027-01-04
library> reserve add --book 1 --member 2
Member 2 added to the waiting list of book 1.
library> loan return --loan 1
Loan 1 returned.
Next in waiting list for book 1: member 2.
library> report overdue
Overdue loans
loan | book | member | due date | days overdue
----------------------------------------
(no rows)
library> exit
```

A ready-made session is in `docs/demo-session.txt`:
`java -jar target/library.jar --data-dir ./demo-data < docs/demo-session.txt`

## 4. Data structure choices

| Where | Structure | Why |
|---|---|---|
| `FileRepository` | `ConcurrentHashMap<ID, T>` | look-up by id is O(1); thread-safe because the auto-save thread reads while the main thread writes |
| `LibraryService.waitingQueue` | `Deque` (`ArrayDeque`) | the waiting list is first in, first out; `peekFirst()` shows who is next |
| `LibraryService.bookIdsOnLoan` | `Set` (`HashSet`) | the question "is this book on loan?" is asked for every listed book; `contains` is O(1) |
| `Args` (options of a command) | `HashMap<String, String>` | key-value look-up, order does not matter |
| `Shell` command registry | `TreeMap<String, Entry>` | `help` prints the commands in alphabetical order |
| `membersPerCityReport` | `TreeMap` (via `groupingBy`) | cities are reported in alphabetical order |
| Results of queries | immutable `List` (`toList()`) | callers cannot change the repository by accident |
| `Book`, `Member`, `Loan`, `Reservation` | `record` | correct `equals`/`hashCode`, immutable, safe as map keys |

## 5. How the course topics are used

| Week | Where |
|---|---|
| 1 Command line | `Main`: `--help`, `--version`, `--data-dir`, `LIBRARY_DATA_DIR`, exit codes 0/2, stdout/stderr |
| 2 Git | one shared repository, several commits, tag `v1.0.0` |
| 3 Maven | `pom.xml`, Maven wrapper, runnable jar, Java 25 |
| 4 Data structures | see section 4 |
| 5 Files | `FileRepository`, `SafeFile` (temp file + `ATOMIC_MOVE`), CSV export, `java.nio.file`, try-with-resources |
| 6 Generics | `Repository<T, ID extends Comparable<ID>>`, `FileRepository<T, ID>`, `JdbcRepository<T, ID>`, `CsvCodec<T>` |
| 7 Annotations | `@Command` registers commands (reflection in `Shell`), `@NotBlank` and `@Range` validate records (`Validator`), `@Override` everywhere |
| 8 Functional programming | lambdas, method references, `Comparator.comparing`, `Optional`, `Predicate` filters |
| 9 Testing | JUnit 5, more than 50 tests including failure cases (`./mvnw test`) |
| 10 Streams | the three reports and all filters |
| 11 Concurrency | `AutoSaver` with `ScheduledExecutorService`, clean shutdown |
| 12 Atomic variables | `IdGenerator` (`AtomicInteger`), `ConcurrentHashMap`, `AtomicBoolean` dirty flag |
| 13-14 Database (bonus) | `DbStorage`, `JdbcRepository`, `Database`: H2, `PreparedStatement` only, transaction with commit/rollback, tables created at start-up, `--storage db` |

## 6. Project layout

```
src/main/java/com/example/library
  Main.java, AutoSaver.java        start-up, options, background auto-save
  cli/       Command, Args, Shell, LibraryCommands
  model/     Book, Member, Loan, Reservation (records)
  service/   LibraryService (business rules), IdGenerator, Report, LibraryException
  repo/      Repository, FileRepository, JdbcRepository, Storage, FileStorage, DbStorage, Database, CsvUtil, CsvCodec, Codecs, SafeFile
  validation/ NotBlank, Range, Validator
src/test/java/...                  JUnit tests
```

## 7. Team

| Name                   | Student no. | Work done                                |
|----------------------- |-------------|------------------------------------------|
| Münevver İlayda Telli  | 10577255260 | Business Rules, Validation & Concurrency |
| Mehmet Emin Özdemir    | 10195767152 | Storage Abstraction, CSV & H2 Database   |
| Arzu Üre               | 10207856324 | Application Entry Point & Reflection CLI |

