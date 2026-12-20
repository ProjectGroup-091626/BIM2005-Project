package com.example.library.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class IdGeneratorTest {

    @Test
    void continuesAfterExistingIds() {
        IdGenerator ids = IdGenerator.after(List.of(3, 7, 5), Integer::intValue); //the max id is 7
        assertEquals(8, ids.next()); // the next one after 7 is 8
    }

    @Test //Concurrency Test
    void threadsNeverGetTheSameId() throws InterruptedException {
        IdGenerator ids = new IdGenerator(0);
        Set<Integer> seen = ConcurrentHashMap.newKeySet(); //creates a thread-safe Set
        ExecutorService pool = Executors.newFixedThreadPool(8); //creates a pool of 8 worker threads
        for (int t = 0; t < 8; t++) {
            pool.submit(() -> {
                for (int i = 0; i < 500; i++) {
                    seen.add(ids.next());
                }
            });
        }
        pool.shutdown(); //stops accepting new tasks
        pool.awaitTermination(10, TimeUnit.SECONDS); // waits up to 10 seconds for all 8 threads to finish
        assertEquals(4000, seen.size()); //Set automatically drops duplicates
    }
}
