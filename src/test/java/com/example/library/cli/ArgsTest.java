package com.example.library.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.library.service.LibraryException;
import java.util.List;
import org.junit.jupiter.api.Test;

/** PURPOSE: Prove bad user input shows a clean error instead of crashing the program. */
class ArgsTest {

    @Test
    void tokenizeKeepsQuotedText() { // spaces inside quotes preserved
        assertEquals(List.of("book", "add", "--title", "Java for Beginners"), Args.tokenize("book add --title \"Java for Beginners\"")); // 4 tokens
    }

    @Test
    void tokenizeUnclosedQuoteFails() { // unclosed quote
        assertThrows(LibraryException.class, () -> Args.tokenize("book add --title \"oops")); // error
    }

    @Test
    void parseReadsOptions() { // read options
        Args args = Args.parse(List.of("--id", "12", "--title", "X")); // two options
        assertEquals(12, args.requiredInt("id")); // as number
        assertEquals("X", args.required("title")); // as text
    }

    @Test
    void optionWithoutValueIsAFlag() { // valueless option is a flag
        assertEquals("true", Args.parse(List.of("--verbose")).required("verbose")); // "true"
    }

    @Test
    void missingRequiredOptionFails() { // required option missing
        assertThrows(LibraryException.class, () -> Args.parse(List.of()).required("title")); // error
    }

    @Test
    void notANumberFails() { // text where number expected
        Args args = Args.parse(List.of("--year", "abc")); // invalid year
        assertThrows(LibraryException.class, () -> args.requiredInt("year")); // error
    }

    @Test
    void unexpectedValueFails() { // token not starting with --
        assertThrows(LibraryException.class, () -> Args.parse(List.of("12"))); // error
    }
}