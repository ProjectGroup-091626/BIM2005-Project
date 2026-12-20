package com.example.library.model;

import java.time.LocalDate;

public record Loan(
        int id, // Unique identifier for the loan transaction
        int bookId, // id of the borrowed book
        int memberId, // id of member who borrowed the book
        LocalDate loanDate, // the date the book was borrowed
        LocalDate dueDate, // the return deadline (loanDate + 14 days)
        LocalDate returnDate // the actual return date, or null if the book has not been returned yet
) {

    public boolean isActive() {
        return returnDate == null;
    }

    public Loan markReturned(LocalDate date) {
        return new Loan(id, bookId, memberId, loanDate, dueDate, date); //a new copy of the Loan with only the returnDate updated because Loan is record(immutable)
    }
}
