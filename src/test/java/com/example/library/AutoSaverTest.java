package com.example.library;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.library.repo.FileStorage;
import com.example.library.service.LibraryService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AutoSaverTest {

    @Test
    void closeStopsTheBackgroundThread() {
        Path dir = TestSupport.tempDir();
        AutoSaver saver = new AutoSaver(new FileStorage(dir, w -> { }), 3600, msg -> { }); // 1 hour
        assertFalse(saver.isTerminated()); //actively running
        saver.close(); // via AutoCloseable
        assertTrue(saver.isTerminated());
    }

    @Test
    void changesAreSavedWithoutCallingFlushByHand() throws Exception {
        Path dir = TestSupport.tempDir();
        FileStorage storage = new FileStorage(dir, w -> { });
        LibraryService service = new LibraryService(storage, TestSupport.clockAt("2027-01-01"));
        try (AutoSaver saver = new AutoSaver(storage, 1, msg -> { })) {
            service.addBook("Auto", "Saved", 2020); //adds a book in memory only without calling storage.flush()
            Thread.sleep(2500); //pauses the test thread for 2.5 seconds to give the background "autosave" thread plenty of time to wake up and run
            assertTrue(Files.exists(dir.resolve("books.csv"))); //created automatically on disk by the background thread
        }
    }
}
