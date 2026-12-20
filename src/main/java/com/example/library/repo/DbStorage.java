package com.example.library.repo;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.util.function.Supplier;

/** Embedded H2 database storage (bonus). Tables are created at start-up. Usage: --storage db */
public final class DbStorage implements Storage {
    // MERGE ... KEY (id) is H2 syntax: insert, or update if the id already exists
    private static final JdbcSql BOOK_SQL = new JdbcSql(
            "SELECT id, title, author, pub_year FROM books ORDER BY id",
            "SELECT id, title, author, pub_year FROM books WHERE id = ?",
            "MERGE INTO books (id, title, author, pub_year) KEY (id) VALUES (?, ?, ?, ?)",
            "DELETE FROM books WHERE id = ?");
    private static final JdbcSql MEMBER_SQL = new JdbcSql(
            "SELECT id, name, email, city FROM members ORDER BY id",
            "SELECT id, name, email, city FROM members WHERE id = ?",
            "MERGE INTO members (id, name, email, city) KEY (id) VALUES (?, ?, ?, ?)",
            "DELETE FROM members WHERE id = ?");
    private static final JdbcSql LOAN_SQL = new JdbcSql(
            "SELECT id, book_id, member_id, loan_date, due_date, return_date FROM loans ORDER BY id",
            "SELECT id, book_id, member_id, loan_date, due_date, return_date FROM loans WHERE id = ?",
            "MERGE INTO loans (id, book_id, member_id, loan_date, due_date, return_date) KEY (id) VALUES (?, ?, ?, ?, ?, ?)",
            "DELETE FROM loans WHERE id = ?");
    private static final JdbcSql RESERVATION_SQL = new JdbcSql(
            "SELECT id, book_id, member_id, created_on FROM reservations ORDER BY id",
            "SELECT id, book_id, member_id, created_on FROM reservations WHERE id = ?",
            "MERGE INTO reservations (id, book_id, member_id, created_on) KEY (id) VALUES (?, ?, ?, ?)",
            "DELETE FROM reservations WHERE id = ?");

    private static final String[] CREATE_TABLES = {
            "CREATE TABLE IF NOT EXISTS books (id INT PRIMARY KEY, title VARCHAR(300) NOT NULL, author VARCHAR(300) NOT NULL, pub_year INT NOT NULL)",
            "CREATE TABLE IF NOT EXISTS members (id INT PRIMARY KEY, name VARCHAR(200) NOT NULL, email VARCHAR(200) NOT NULL, city VARCHAR(100) NOT NULL)",
            "CREATE TABLE IF NOT EXISTS loans (id INT PRIMARY KEY, book_id INT NOT NULL, member_id INT NOT NULL, loan_date DATE NOT NULL, due_date DATE NOT NULL, return_date DATE)",
            "CREATE TABLE IF NOT EXISTS reservations (id INT PRIMARY KEY, book_id INT NOT NULL, member_id INT NOT NULL, created_on DATE NOT NULL)"
    };

    private final Database db;
    private final Repository<Book, Integer> books;
    private final Repository<Member, Integer> members;
    private final Repository<Loan, Integer> loans;
    private final Repository<Reservation, Integer> reservations;

    /** Opens a file-based H2 database inside the given folder. */
    public static DbStorage inDirectory(Path dataDir) {
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            throw new StorageException("Cannot create " + dataDir, e);
        }
        String path = dataDir.toAbsolutePath().resolve("library-db").toString().replace('\\', '/');
        return new DbStorage("jdbc:h2:file:" + path);
    }

    public DbStorage(String jdbcUrl) {
        this.db = new Database(jdbcUrl);
        createTables();
        this.books = new JdbcRepository<>(db, BOOK_SQL,
                rs -> new Book(rs.getInt("id"), rs.getString("title"), rs.getString("author"), rs.getInt("pub_year")),
                (ps, b) -> {
                    ps.setInt(1, b.id());
                    ps.setString(2, b.title());
                    ps.setString(3, b.author());
                    ps.setInt(4, b.year());
                });
        this.members = new JdbcRepository<>(db, MEMBER_SQL,
                rs -> new Member(rs.getInt("id"), rs.getString("name"), rs.getString("email"), rs.getString("city")),
                (ps, m) -> {
                    ps.setInt(1, m.id());
                    ps.setString(2, m.name());
                    ps.setString(3, m.email());
                    ps.setString(4, m.city());
                });
        this.loans = new JdbcRepository<>(db, LOAN_SQL,
                rs -> new Loan(rs.getInt("id"), rs.getInt("book_id"), rs.getInt("member_id"),
                        rs.getObject("loan_date", LocalDate.class), rs.getObject("due_date", LocalDate.class),
                        rs.getObject("return_date", LocalDate.class)),
                (ps, l) -> {
                    ps.setInt(1, l.id());
                    ps.setInt(2, l.bookId());
                    ps.setInt(3, l.memberId());
                    ps.setObject(4, l.loanDate());
                    ps.setObject(5, l.dueDate());
                    if (l.returnDate() == null) {
                        ps.setNull(6, Types.DATE);
                    } else {
                        ps.setObject(6, l.returnDate());
                    }
                });
        this.reservations = new JdbcRepository<>(db, RESERVATION_SQL,
                rs -> new Reservation(rs.getInt("id"), rs.getInt("book_id"), rs.getInt("member_id"), rs.getObject("created_on", LocalDate.class)),
                (ps, r) -> {
                    ps.setInt(1, r.id());
                    ps.setInt(2, r.bookId());
                    ps.setInt(3, r.memberId());
                    ps.setObject(4, r.createdOn());
                });
    }

    private void createTables() {
        for (String ddl : CREATE_TABLES) {
            try (PreparedStatement ps = db.connection().prepareStatement(ddl)) {
                ps.execute();
            } catch (SQLException e) {
                throw new StorageException("Cannot create tables", e);
            }
        }
    }

    @Override
    public Repository<Book, Integer> books() {
        return books;
    }

    @Override
    public Repository<Member, Integer> members() {
        return members;
    }

    @Override
    public Repository<Loan, Integer> loans() {
        return loans;
    }

    @Override
    public Repository<Reservation, Integer> reservations() {
        return reservations;
    }

    @Override
    public <R> R inTransaction(Supplier<R> work) {
        return db.inTransaction(work);
    }

    @Override
    public void flush() {
        // nothing to do: outside a transaction, auto-commit writes every statement at once
    }

    @Override
    public void close() {
        db.close();
    }
}