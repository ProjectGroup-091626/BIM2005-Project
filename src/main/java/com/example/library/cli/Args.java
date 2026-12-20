package com.example.library.cli;

import com.example.library.service.LibraryException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * PURPOSE: Tokenize the user's input line and parse options like "--title Java --year 2024".
 * Every error is a LibraryException so invalid input shows a clear message instead of crashing.
 */
public final class Args {
    private final Map<String, String> options; // option name -> value

    private Args(Map<String, String> options) { // only parse() can construct
        this.options = options; // store map
    }

    /** Splits line into tokens; spaces inside double quotes are preserved: add --title "Java for Beginners". */
    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>(); // result
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasToken = false; // distinguish empty quotes ("") as a token
        for (char c : line.toCharArray()) {
            if (c == '"') {
                inQuotes = !inQuotes;
                hasToken = true; // quote started a token
            } else if (Character.isWhitespace(c) && !inQuotes) { // whitespace outside quotes = token end
                if (hasToken) { // if buffered token exists
                    tokens.add(current.toString());
                    current.setLength(0); // clear for next token
                    hasToken = false; // reset flag
                }
            } else { // ordinary char (or space inside quotes)
                current.append(c);
                hasToken = true; // token started
            }
        }
        if (inQuotes) { // end of line with unclosed quote
            throw new LibraryException("Unclosed quote in command.");
        }
        if (hasToken) { // final token
            tokens.add(current.toString());
        }
        return tokens;
    }

    /** Reads "--name value" pairs. An option without a value is treated as a flag ("true"). */
    public static Args parse(List<String> tokens) {
        Map<String, String> options = new HashMap<>();
        for (int i = 0; i < tokens.size(); i++) { // iterate tokens
            String token = tokens.get(i); // current token
            if (!token.startsWith("--") || token.length() == 2) { // unexpected positional value
                throw new LibraryException("Unexpected value '" + token + "'. Options look like --name value.");
            }
            String key = token.substring(2); // strip leading "--"
            boolean hasValue = i + 1 < tokens.size() && !tokens.get(i + 1).startsWith("--"); // is next token a value?
            if (hasValue) {
                options.put(key, tokens.get(i + 1)); // store option
                i++;
            } else { // no value
                throw new LibraryException("Option --" + key + " needs a value."); // store as flag
            }
        }
        return new Args(options);
    }

    public Optional<String> get(String key) {
        return Optional.ofNullable(options.get(key));
    }

    public String required(String key) { // required string option
        return get(key).orElseThrow(() -> new LibraryException("Missing option --" + key + ".")); // clear error if missing
    }

    public Optional<Integer> getInt(String key) { // optional int option
        return get(key).map(value -> parseInt(key, value)); // parse if present
    }

    public int requiredInt(String key) {
        return parseInt(key, required(key)); // check presence first, then parse
    }

    private static int parseInt(String key, String value) { // safe int parsing
        try { // might not be a number
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new LibraryException("Option --" + key + " must be a whole number, got '" + value + "'.");
        }
    }
}