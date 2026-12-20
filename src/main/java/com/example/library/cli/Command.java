package com.example.library.cli;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * PURPOSE : Annotation registering a method as a "terminal command". On startup, Shell
 * discovers @Command methods in LibraryCommands via reflection and builds the command table.
 * Adding a command = writing a new method with @Command; no other files need changes.
 */
@Retention(RetentionPolicy.RUNTIME) // must be RUNTIME to be read at runtime
@Target(ElementType.METHOD)
public @interface Command {
    String name(); // command name to type, e.g. "book add"
    String description(); // description shown in help output
    String usage() default ""; // example usage
}