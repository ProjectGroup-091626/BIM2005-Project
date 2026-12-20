package com.example.library.repo;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Writes a file safely: first to a temp file in the same folder, then moves it over the target with ATOMIC_MOVE. */
public final class SafeFile {
    private SafeFile() { }

    public static void write(Path target, List<String> lines) throws IOException {
        Path dir = target.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        // temp file in the SAME folder: ATOMIC_MOVE does not work across disks
        Path temp = Files.createTempFile(dir, "library", ".tmp");
        try {
            try (BufferedWriter out = Files.newBufferedWriter(temp)) {
                for (String line : lines) {
                    out.write(line);
                    out.newLine();
                }
            }
            try {
                // readers see either the old file or the new one, never half a file
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}