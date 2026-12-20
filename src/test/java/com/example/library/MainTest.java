package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** PURPOSE: Prove --help, --version, --data-dir, env var, exit codes, and stdout/stderr separation. */
class MainTest {
    private String out; // stdout of last run
    private String err; // stderr of last run

    private int run(Map<String, String> env, String input, String... args) { // run program with fake I/O
        ByteArrayOutputStream o = new ByteArrayOutputStream(); // stdout
        ByteArrayOutputStream e = new ByteArrayOutputStream(); // stderr
        int code = Main.run(args, new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(o, true, StandardCharsets.UTF_8), new PrintStream(e, true, StandardCharsets.UTF_8), env);
        out = o.toString(StandardCharsets.UTF_8); // save stdout
        err = e.toString(StandardCharsets.UTF_8); // save stderr
        return code; // exit code
    }

    @Test
    void helpExitsWithZeroAndPrintsToStdout() { // --help
        assertEquals(0, run(Map.of(), "", "--help")); // exit code 0
        assertTrue(out.contains("Usage:") && err.isEmpty()); // help on stdout, stderr empty
    }

    @Test
    void versionExitsWithZero() { // --version
        assertEquals(0, run(Map.of(), "", "--version")); // exit code 0
        assertTrue(out.startsWith("library ")); // "library 1.0.0" format
    }

    @Test
    void unknownOptionExitsWithTwoAndPrintsToStderr() { // wrong usage
        assertEquals(2, run(Map.of(), "", "--nope")); // exit code 2
        assertTrue(err.contains("Unknown option") && out.isEmpty()); // error on stderr, stdout empty
    }

    @Test
    void missingOptionValueExitsWithTwo() { // option missing value
        assertEquals(2, run(Map.of(), "", "--data-dir")); // exit code 2
    }

    @Test
    void invalidStorageExitsWithTwo() { // invalid storage type
        assertEquals(2, run(Map.of(), "", "--storage", "tape")); // exit code 2
        assertTrue(err.contains("--storage")); // message mentions option
    }

    @Test // environment variable
    void environmentVariableChoosesTheDataFolder() throws Exception { // LIBRARY_DATA_DIR
        Path dir = TestSupport.tempDir(); // clean folder
        int code = run(Map.of("LIBRARY_DATA_DIR", dir.toString()), "book add --title A --author B --year 2020\nexit\n"); // no option given
        assertEquals(0, code); // success
        assertTrue(Files.exists(dir.resolve("books.csv"))); // data written to env folder (flush on exit)
    }

    @Test // precedence
    void commandLineOptionBeatsEnvironmentVariable() { // --data-dir overrides env var
        Path envDir = TestSupport.tempDir(); // env var folder
        Path optionDir = TestSupport.tempDir(); // option folder
        run(Map.of("LIBRARY_DATA_DIR", envDir.toString()), "book add --title A --author B --year 2020\nexit\n", "--data-dir", optionDir.toString()); // both given
        assertTrue(Files.exists(optionDir.resolve("books.csv"))); // option won
        assertTrue(!Files.exists(envDir.resolve("books.csv"))); // env var not used
    }

    @Test // resilience
    void badInputNeverCrashesAndExitCodeStaysZero() { // bad input
        Path dir = TestSupport.tempDir(); // clean folder
        int code = run(Map.of(), "???\nbook add --year abc\nloan borrow --book 1 --member 1\nexit\n", "--data-dir", dir.toString()); // three bad commands
        assertEquals(0, code); // program did not crash
        assertTrue(err.contains("Error:")); // errors written to stderr
    }
}