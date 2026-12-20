package com.example.library.cli;

import com.example.library.service.LibraryException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * PURPOSE: Interactive command shell ("library> " prompt). Two responsibilities:
 *  1) Discover @Command methods via reflection and build the command table,
 *  2) Dispatch user input to the right method and NEVER crash on errors.
 * Results go to stdout, errors go to stderr.
 */
public final class Shell {

    private record Entry(Method method, Command info) { }

    private final Object commands; // object holding @Command methods (LibraryCommands)
    private final Map<String, Entry> registry = new TreeMap<>(); // command name -> method; TreeMap: alphabetical help
    private final BufferedReader in;
    private final PrintStream out;
    private final PrintStream err;

    public Shell(Object commands, BufferedReader in, PrintStream out, PrintStream err) {
        this.commands = commands;
        this.in = in;
        this.out = out;
        this.err = err;
        for (Method method : commands.getClass().getDeclaredMethods()) { // scan all declared methods (reflection)
            Command info = method.getAnnotation(Command.class); // @Command present? else null
            if (info != null) {
                registry.put(info.name(), new Entry(method, info));
            }
        }
    }

    /** Main loop: read line, execute, print result; exit on "exit" or EOF. */
    public void run() { // run shell
        while (true) { // until user exits
            out.print("library> ");
            out.flush();
            String line;
            try { // reading can fail
                line = in.readLine(); // read one line; null on EOF
            } catch (IOException e) {
                err.println("Error: cannot read input (" + e.getMessage() + ")"); // report error
                return; // exit shell
            }
            if (line == null) { // EOF (Ctrl+D or pipe end)
                out.println(); // leave prompt line clean
                return;
            }
            String trimmed = line.strip(); // trim whitespace
            if (trimmed.equals("exit") || trimmed.equals("quit")) {
                return;
            }
            try { // don't let one line's error kill the shell
                String result = execute(trimmed); // execute line
                if (!result.isEmpty()) {
                    out.println(result);
                }
            } catch (LibraryException e) { // expected user errors
                err.println("Error: " + e.getMessage());
            } catch (RuntimeException e) { // even unexpected errors shouldn't crash the program
                err.println("Error: unexpected problem (" + e + ")");
            }
        }
    }

    /** Executes a single line and returns output text (also used in tests). */
    public String execute(String line) { // line -> output text
        List<String> tokens = Args.tokenize(line);
        if (tokens.isEmpty()) {
            return ""; // nothing to do
        }
        if (tokens.get(0).equals("help")) { // help is built into the shell
            return help();
        }
        String two = tokens.size() >= 2 ? tokens.get(0) + " " + tokens.get(1) : ""; // two-word name like "book add"
        Entry entry; // matched command
        int skip; // how many tokens form the command name
        if (registry.containsKey(two)) { // try two-word command first
            entry = registry.get(two);
            skip = 2; // two-word command name
        } else if (registry.containsKey(tokens.get(0))) { // single-word command
            entry = registry.get(tokens.get(0));
            skip = 1; // one-word command name
        } else {
            String shown = tokens.size() >= 2 ? two : tokens.get(0); // name to display in error
            throw new LibraryException("Unknown command '" + shown + "'. Type 'help' to see all commands.");
        }
        Args args = Args.parse(tokens.subList(skip, tokens.size())); // parse remaining tokens as options
        try { // reflection call
            Object result = entry.method().invoke(commands, args); // invoke @Command method
            return result == null ? "" : result.toString(); // methods return text
        } catch (InvocationTargetException e) { // exceptions thrown INSIDE the method are wrapped here
            Throwable cause = e.getCause(); // root cause
            if (cause instanceof LibraryException libraryException) { // user error
                throw libraryException; // rethrow as-is
            }
            throw new LibraryException("Unexpected problem: " + cause);
        } catch (IllegalAccessException e) { // inaccessible method
            throw new LibraryException("Command is not accessible: " + e.getMessage());
        }
    }

    private String help() { // formats command list
        StringBuilder text = new StringBuilder("Commands:\n");
        for (Map.Entry<String, Entry> e : registry.entrySet()) {
            Command info = e.getValue().info(); // annotation info
            text.append("  ").append(e.getKey()).append(" - ").append(info.description()).append('\n'); // name and description
            if (!info.usage().isEmpty()) { // if usage example exists
                text.append("      usage: ").append(info.usage()).append('\n');
            }
        }
        text.append("  help - Show this list\n  exit - Save and quit"); // built-in shell commands
        return text.toString();
    }
}