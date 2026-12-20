package com.example.library.repo;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** CSV file storage: one file per entity in the data folder. */
public final class FileStorage implements Storage {
    private final Repository<Book, Integer> books;
    private final Repository<Member, Integer> members;
    private final Repository<Loan, Integer> loans;
    private final Repository<Reservation, Integer> reservations;

    public FileStorage(Path dataDir, Consumer<String> warn) {
        this.books = new FileRepository<>(dataDir.resolve("books.csv"), Codecs.BOOKS, Book::id, warn);
        this.members = new FileRepository<>(dataDir.resolve("members.csv"), Codecs.MEMBERS, Member::id, warn);
        this.loans = new FileRepository<>(dataDir.resolve("loans.csv"), Codecs.LOANS, Loan::id, warn);
        this.reservations = new FileRepository<>(dataDir.resolve("reservations.csv"), Codecs.RESERVATIONS, Reservation::id, warn);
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
        // no real rollback for files: LibraryService validates first, then writes
        return work.get();
    }

    @Override
    public void flush() {
        books.flush();
        members.flush();
        loans.flush();
        reservations.flush();
    }

    @Override
    public void close() {
        flush();
    }
}