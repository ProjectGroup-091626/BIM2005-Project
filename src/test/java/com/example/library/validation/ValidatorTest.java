package com.example.library.validation;

import static org.junit.jupiter.api.Assertions.*;
import com.example.library.model.Book;
import com.example.library.service.LibraryException;
import org.junit.jupiter.api.Test;

class ValidatorTest {
    @Test
    void validBookHasNoErrors() {
        assertTrue(Validator.validate(new Book(1, "Java", "Jane", 2024)).isEmpty()); // if error list is empty, there is no errors
    }

    @Test
    void blankTitleIsReported() {
        var errors = Validator.validate(new Book(1, "  ", "Jane", 2024));
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).startsWith("title"));
    }

    @Test
    void yearOutOfRangeIsReported() {
        var errors = Validator.validate(new Book(1, "Java", "Jane", 5000));
        assertTrue(errors.get(0).contains("not between"));
    }

    @Test
    void checkThrowsLibraryException() { //Validator.check(...) throws a LibraryException when fields are invalid
        assertThrows(LibraryException.class, () -> Validator.check(new Book(1, "", "", 1)));
    }
}
