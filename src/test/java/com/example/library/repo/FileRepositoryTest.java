package com.example.library.repo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.library.TestSupport;
import com.example.library.model.Book;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;


class FileRepositoryTest {

    private FileRepository<Book, Integer> open(Path dir, List<String> warnings) {
        return new FileRepository<>(dir.resolve("books.csv"), Codecs.BOOKS, Book::id, warnings::add);
    }

    @Test
    void savedBooksComeBackAfterRestart() {
        Path dir = TestSupport.tempDir();
        FileRepository<Book, Integer> first = open(dir, new ArrayList<>());
        first.save(new Book(1, "Java, 3rd Edition", "Jane", 2024));
        first.flush();
        FileRepository<Book, Integer> second = open(dir, new ArrayList<>());
        assertEquals("Java, 3rd Edition", second.findById(1).orElseThrow().title());
    }

    @Test
    void deleteIsPersisted() {
        Path dir = TestSupport.tempDir();
        FileRepository<Book, Integer> repo = open(dir, new ArrayList<>());
        repo.save(new Book(1, "A", "X", 2000));
        repo.flush();
        assertTrue(repo.deleteById(1));
        repo.flush();
        assertTrue(open(dir, new ArrayList<>()).findAll().isEmpty());
    }

    @Test
    void badLineIsSkippedWithWarning() throws IOException {
        Path dir = TestSupport.tempDir();
        Files.writeString(dir.resolve("books.csv"), "id,title,author,year\n1,Good,Jane,2020\nabc,Broken,Bob,2021\n");
        List<String> warnings = new ArrayList<>();
        FileRepository<Book, Integer> repo = open(dir, warnings);
        assertEquals(1, repo.findAll().size());
        assertEquals(1, warnings.size());
    }

    @Test
    void flushLeavesNoTemporaryFiles() throws IOException {
        Path dir = TestSupport.tempDir();
        FileRepository<Book, Integer> repo = open(dir, new ArrayList<>());
        repo.save(new Book(1, "A", "X", 2000));
        repo.flush();
        try (Stream<Path> files = Files.list(dir)) {
            assertFalse(files.anyMatch(p -> p.toString().endsWith(".tmp")));
        }
    }
}