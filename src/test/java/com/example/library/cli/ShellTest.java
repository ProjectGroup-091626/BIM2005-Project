package com.example.library.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.library.TestSupport;
import com.example.library.repo.FileStorage;
import com.example.library.service.LibraryException;
import com.example.library.service.LibraryService;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PURPOSE: Prove @Command methods are discovered/executed and bad input doesn't crash shell. */
class ShellTest {
    private Shell shell;

    @BeforeEach
    void setUp() {
        LibraryService service = new LibraryService(new FileStorage(TestSupport.tempDir(), w -> { }), TestSupport.clockAt("2027-01-01")); // clean service
        shell = new Shell(new LibraryCommands(service), new BufferedReader(new StringReader("")), System.out, System.err); // input unused
    }

    @Test
    void quotedArgumentsReachTheCommand() { // quoted title
        assertEquals("Book 1 added.", shell.execute("book add --title \"Java for Beginners\" --author \"Jane Doe\" --year 2024")); // sample session output
        assertTrue(shell.execute("book find --id 1").contains("Java for Beginners")); // retrievable
    }

    @Test
    void bookListCanFilterByStatus() { // onloan / available filter
        shell.execute("book add --title A --author X --year 2020"); // book 1
        shell.execute("book add --title B --author X --year 2021"); // book 2
        shell.execute("member add --name Alice --email a@x.com"); // member 1
        shell.execute("loan borrow --book 1 --member 1"); // book 1 on loan
        assertTrue(shell.execute("book list --status available").contains("B")); // available: B
        assertTrue(shell.execute("book list --status onloan").contains("[ON LOAN]")); // on loan: A
        assertThrows(LibraryException.class, () -> shell.execute("book list --status broken")); // invalid status
    }

    @Test
    void unknownCommandGivesCleanError() {
        LibraryException e = assertThrows(LibraryException.class, () -> shell.execute("fly away")); // error
        assertTrue(e.getMessage().contains("Unknown command"));
    }

    @Test
    void missingOptionGivesCleanError() {
        LibraryException e = assertThrows(LibraryException.class, () -> shell.execute("book add --title X")); // missing author and year
        assertTrue(e.getMessage().contains("Missing option"));
    }

    @Test
    void helpListsAnnotatedCommands() {
        String help = shell.execute("help"); // help text
        assertTrue(help.contains("book add") && help.contains("report export") && help.contains("loan borrow")); // commands listed
    }

    @Test
    void runLoopSurvivesBadInput() { // loop continues after bad input
        LibraryService service = new LibraryService(new FileStorage(TestSupport.tempDir(), w -> { }), TestSupport.clockAt("2027-01-01")); // clean service
        String input = "garbage\nbook add --title\nbook add --title A --author B --year 2020\nexit\n"; // two bad lines, one good line
        ByteArrayOutputStream out = new ByteArrayOutputStream(); // capture stdout
        ByteArrayOutputStream err = new ByteArrayOutputStream(); // capture stderr
        new Shell(new LibraryCommands(service), new BufferedReader(new StringReader(input)),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8)).run(); // run shell
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("Book 1 added.")); // good line ran
        assertTrue(err.toString(StandardCharsets.UTF_8).contains("Error: Unknown command")); // bad line went to stderr
    }
}