package com.example.library.repo;

import com.example.library.model.Book;
import com.example.library.model.Loan;
import com.example.library.model.Member;
import com.example.library.model.Reservation;
import java.time.LocalDate;
import java.util.List;

/** CSV codecs for the four entities. */
public final class Codecs {
    private Codecs() { }

    private static void expect(List<String> fields, int count) {
        if (fields.size() != count) {
            throw new IllegalArgumentException("expected " + count + " fields, found " + fields.size());
        }
    }

    public static final CsvCodec<Book> BOOKS = CsvCodec.of(
            List.of("id", "title", "author", "year"),
            b -> List.of(String.valueOf(b.id()), b.title(), b.author(), String.valueOf(b.year())),
            f -> {
                expect(f, 4);
                return new Book(Integer.parseInt(f.get(0)), f.get(1), f.get(2), Integer.parseInt(f.get(3)));
            });

    public static final CsvCodec<Member> MEMBERS = CsvCodec.of(
            List.of("id", "name", "email", "city"),
            m -> List.of(String.valueOf(m.id()), m.name(), m.email(), m.city()),
            f -> {
                expect(f, 4);
                return new Member(Integer.parseInt(f.get(0)), f.get(1), f.get(2), f.get(3));
            });

    public static final CsvCodec<Loan> LOANS = CsvCodec.of(
            List.of("id", "bookId", "memberId", "loanDate", "dueDate", "returnDate"),
            l -> List.of(String.valueOf(l.id()), String.valueOf(l.bookId()), String.valueOf(l.memberId()),
                    l.loanDate().toString(), l.dueDate().toString(),
                    l.returnDate() == null ? "" : l.returnDate().toString()),
            f -> {
                expect(f, 6);
                LocalDate returned = f.get(5).isBlank() ? null : LocalDate.parse(f.get(5));
                return new Loan(Integer.parseInt(f.get(0)), Integer.parseInt(f.get(1)), Integer.parseInt(f.get(2)),
                        LocalDate.parse(f.get(3)), LocalDate.parse(f.get(4)), returned);
            });

    public static final CsvCodec<Reservation> RESERVATIONS = CsvCodec.of(
            List.of("id", "bookId", "memberId", "createdOn"),
            r -> List.of(String.valueOf(r.id()), String.valueOf(r.bookId()), String.valueOf(r.memberId()), r.createdOn().toString()),
            f -> {
                expect(f, 4);
                return new Reservation(Integer.parseInt(f.get(0)), Integer.parseInt(f.get(1)), Integer.parseInt(f.get(2)), LocalDate.parse(f.get(3)));
            });
}