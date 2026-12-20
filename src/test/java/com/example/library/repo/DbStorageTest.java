package com.example.library.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.library.TestSupport;
import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.service.LibraryException;
import com.example.library.service.LibraryService;
import org.junit.jupiter.api.Test;


class DbStorageTest {

    private DbStorage newDb() {
        return new DbStorage("jdbc:h2:mem:test" + System.nanoTime());
    }

    @Test
    void saveFindAndDeleteWork() {
        try (DbStorage db = newDb()) {
            db.books().save(new Book(1, "Java", "Jane", 2024));
            assertEquals("Java", db.books().findById(1).orElseThrow().title());
            db.books().save(new Book(1, "Java 2", "Jane", 2025));
            assertEquals(1, db.books().findAll().size());
            assertTrue(db.books().deleteById(1));
            assertTrue(db.books().findById(1).isEmpty());
        }
    }

    @Test
    void nullReturnDateIsStoredAndRead() {
        try (DbStorage db = newDb()) {
            db.loans().save(new Loan(1, 1, 1, java.time.LocalDate.parse("2027-01-01"), java.time.LocalDate.parse("2027-01-15"), null));
            assertTrue(db.loans().findById(1).orElseThrow().isActive());
        }
    }

    @Test
    void transactionIsRolledBackOnError() {
        try (DbStorage db = newDb()) {
            assertThrows(IllegalStateException.class, () -> db.runInTransaction(() -> {
                db.books().save(new Book(1, "Ghost", "Nobody", 2020));
                throw new IllegalStateException("boom");
            }));
            assertTrue(db.books().findAll().isEmpty());
        }
    }

    @Test
    void borrowAndReturnWorkOnTheDatabase() {
        try (DbStorage db = newDb()) {
            LibraryService service = new LibraryService(db, TestSupport.clockAt("2027-01-01"));
            int book = service.addBook("A", "B", 2020).id();
            int alice = service.addMember("Alice", "alice@example.com", "Antalya").id();
            Loan loan = service.borrow(book, alice);
            assertThrows(LibraryException.class, () -> service.borrow(book, alice));
            service.returnBook(loan.id());
            assertTrue(service.activeLoanOf(book).isEmpty());
        }
    }
}