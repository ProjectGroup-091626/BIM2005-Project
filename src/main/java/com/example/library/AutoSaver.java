package com.example.library;

import com.example.library.repo.Storage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;


//automatically saves your library data to disk every N seconds while the user is typing commands in the terminal
public final class AutoSaver implements AutoCloseable {
    private final ScheduledExecutorService scheduler; // schedules the periodic save
    private final Storage storage;
    private final Consumer<String> errors;

    public AutoSaver(Storage storage, int periodSeconds, Consumer<String> errors) {
        this.storage = storage;
        this.errors = errors;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "autosave");
            thread.setDaemon(true); //if the main program finishes, this background thread will not keep the JVM alive
            return thread;
        });
        this.scheduler.scheduleWithFixedDelay(this::saveQuietly, periodSeconds, periodSeconds, TimeUnit.SECONDS);
        //using FixedDelay instead of FixedRate to prevent overlapping disk writes and keeps the background thread light
    }

    private void saveQuietly() { // scheduled task
        try {   //to report the error and keep auto-save alive for the next cycle
            storage.flush();
        } catch (RuntimeException e) {
            errors.accept("Auto-save failed: " + e.getMessage());
        }
    }

    public boolean isTerminated() { //Returns true only when all tasks have finished running after a shutdown request
        return scheduler.isTerminated();
    }


    @Override
    public void close() {
        scheduler.shutdown();
        //Starts a polite shutdown. It stops accepting new tasks, cancels future periodic delays, but lets any save
        //that is currently in the middle of writing finish so your CSV file isn't left half-written or corrupted
        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) { // pauses the main thread for up to 5 seconds
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
