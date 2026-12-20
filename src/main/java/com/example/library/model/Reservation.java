package com.example.library.model;

import java.time.LocalDate;

//handles the waiting list business rule
//when a member wants a book that is already borrowed by someone else and has to wait until it is returned
//when returnDate == null
public record Reservation(
        int id,
        int bookId, // The ID of the book that is currently on loan and being waited for.
        int memberId, // The ID of the member waiting in line
        LocalDate createdOn //The date the member entered the waiting list.
) { }
