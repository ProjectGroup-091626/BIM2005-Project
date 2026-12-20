package com.example.library;

import com.example.library.cli.LibraryCommands;
import com.example.library.cli.Shell;
import com.example.library.repo.DbStorage;
import com.example.library.repo.FileStorage;
import com.example.library.repo.Storage;
import com.example.library.repo.StorageException;
import com.example.library.service.LibraryService;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;
import java.util.Properties;

/**
 * PURPOSE: Program entry point. Reads CLI options, uses environment variable,
 * returns proper exit code: 0 success, 2 wrong usage, 1 runtime problem.
 * Results go to stdout, errors go to stderr.
 */
public final class Main {
    private static final String USAGE = String.join("\n",
            "Usage: java -jar library.jar [options]",
            "",
            "Options:",
            "  --data-dir <dir>         Folder for the data files (default: $LIBRARY_DATA_DIR or ./data)",
            "  --storage <file|db>      Storage type: CSV files or embedded H2 database (default: file)",
            "  --autosave-seconds <n>   Auto-save interval for file storage (default: 60)",
            "  --version                Print the version and exit",
            "  --help                   Print this help and exit",
            "",
            "Environment:",
            "  LIBRARY_DATA_DIR         Data folder used when --data-dir is not given (default: ./data)",
            "",
            "Exit codes: 0 success, 1 runtime problem, 2 wrong usage.",
            "Inside the program type 'help' to see all commands.");

    /** Parsed options. */
    private record Options(boolean help, boolean version, Path dataDir, String storage, int autosaveSeconds) { } // immutable option holder

    private Main() { } // prevent instantiation

    public static void main(String[] args) {
        int code = run(args, System.in, System.out, System.err, System.getenv()); // actual work in run() (for testability)
        System.exit(code); // pass exit code to OS
    }

    /** Full program: tests also call this method with fake I/O. Returns exit code. */
    @SuppressWarnings("try") // autoSaver is not used in body, opened for SHUTDOWN behavior (warning intentionally suppressed)
    public static int run(String[] args, InputStream in, PrintStream out, PrintStream err, Map<String, String> env) { // dependencies as parameters
        Options options; // parsed options
        try {
            options = parse(args, env); // read options
        } catch (IllegalArgumentException e) { // unknown option, missing value...
            err.println("Error: " + e.getMessage());
            err.println("Try: java -jar library.jar --help");
            return 2; // wrong usage = 2
        }
        if (options.help()) {
            out.println(USAGE);
            return 0; // success
        }
        if (options.version()) { // --version
            out.println("library " + version());
            return 0;
        }
        try { // storage and shell
            Files.createDirectories(options.dataDir()); // create data directory if missing
            try (Storage storage = openStorage(options, err); // storage (final save on close)
                 AutoSaver autoSaver = new AutoSaver(storage, options.autosaveSeconds(), err::println)) { // background saver; closes first
                LibraryService service = new LibraryService(storage, Clock.systemDefaultZone()); // business logic
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                new Shell(new LibraryCommands(service), reader, out, err).run(); // run until user exits
            } // on try exit, autoSaver.close() runs first, then storage.close() (final flush): clean shutdown
            return 0;
        } catch (IOException | StorageException e) { // folder/file/database problem
            err.println("Error: storage problem: " + e.getMessage());
            return 1; // runtime problem
        }
    }

    private static Storage openStorage(Options options, PrintStream err) {
        return switch (options.storage()) {
            case "db" -> DbStorage.inDirectory(options.dataDir()); // H2 database
            default -> new FileStorage(options.dataDir(), err::println); // default: CSV files
        };
    }

    private static Options parse(String[] args, Map<String, String> env) {
        boolean help = false; // was --help given?
        boolean version = false; // was --version given?
        Path dataDir = Path.of(env.getOrDefault("LIBRARY_DATA_DIR", "./data")); // env var, else default ./data
        String storage = "file";
        int autosave = 60; // default auto-save interval (seconds)
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--help", "-h" -> help = true;
                case "--version" -> version = true;
                case "--data-dir" -> dataDir = Path.of(valueAfter(args, ++i, "--data-dir")); // CLI overrides env var
                case "--storage" -> {
                    storage = valueAfter(args, ++i, "--storage"); // read value
                    if (!storage.equals("file") && !storage.equals("db")) { // only two valid values
                        throw new IllegalArgumentException("--storage must be 'file' or 'db', got '" + storage + "'");
                    }
                }
                case "--autosave-seconds" -> { // auto-save interval
                    String text = valueAfter(args, ++i, "--autosave-seconds"); // read value
                    try { // might not be a number
                        autosave = Integer.parseInt(text); // parse
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("--autosave-seconds must be a whole number, got '" + text + "'");
                    }
                    if (autosave < 1) { // zero or negative makes no sense
                        throw new IllegalArgumentException("--autosave-seconds must be at least 1");
                    }
                }
                default -> throw new IllegalArgumentException("Unknown option: " + args[i]); // unrecognized argument
            }
        }
        return new Options(help, version, dataDir, storage, autosave);
    }

    private static String valueAfter(String[] args, int index, String option) {
        if (index >= args.length) { // if no value provided
            throw new IllegalArgumentException("Option " + option + " needs a value");
        }
        return args[index];
    }

    private static String version() { // reads version from version.properties (populated by Maven filtering)
        try (InputStream stream = Main.class.getResourceAsStream("/version.properties")) { // file inside jar
            if (stream == null) { // if file not found
                return "unknown"; // silent default
            }
            Properties properties = new Properties(); // key=value reader
            properties.load(stream); // load file
            return properties.getProperty("version", "unknown"); // version number
        } catch (IOException e) {
            return "unknown";
        }
    }
}