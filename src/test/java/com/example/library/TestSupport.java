package com.example.library;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class TestSupport {
    private TestSupport() { }

    public static Path tempDir() {
        try {
            return Files.createTempDirectory("library-test");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Clock clockAt(String isoDate) {
        return Clock.fixed(LocalDate.parse(isoDate).atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }
}