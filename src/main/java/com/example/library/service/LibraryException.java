package com.example.library.service;

//used to signal business-rule violations (such as trying to borrow a 4th book or delete a book that is on loan)
//CLI layer can catch it and show a clean message instead of crashing
public class LibraryException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    public LibraryException(String message) {
        super(message);
    }
}
