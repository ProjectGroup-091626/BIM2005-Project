package com.example.library.repo;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import java.util.function.Supplier;

/** Groups the four repositories and transaction support. LibraryService only depends on this interface. */
public interface Storage extends AutoCloseable {
    Repository<Book, Integer> books();
    Repository<Member, Integer> members();
    Repository<Loan, Integer> loans();
    Repository<Reservation, Integer> reservations();

    /** Runs work as one transaction. In the database version, a failure rolls back every change. */
    <R> R inTransaction(Supplier<R> work);

    /** Shortcut for work without a result. */
    default void runInTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    void flush();

    @Override
    void close();
}