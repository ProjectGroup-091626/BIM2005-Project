package com.example.library.repo;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * File-based Repository. Records are kept in a ConcurrentHashMap, loaded from a CSV file at start-up
 * and written back safely by flush(). The map is concurrent because the auto-save thread runs flush()
 * while the main thread changes records.
 */
public final class FileRepository<T, ID extends Comparable<ID>> implements Repository<T, ID> {
    private final Path file;
    private final CsvCodec<T> codec;
    private final Function<T, ID> idOf;
    private final Consumer<String> warn;
    // concurrent: the auto-save thread reads while the main thread writes
    private final Map<ID, T> items = new ConcurrentHashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    public FileRepository(Path file, CsvCodec<T> codec, Function<T, ID> idOf, Consumer<String> warn) {
        this.file = file;
        this.codec = codec;
        this.idOf = idOf;
        this.warn = warn;
        load();
    }

    private void load() {
        try (BufferedReader in = Files.newBufferedReader(file)) {
            String line;
            int number = 0;
            while ((line = in.readLine()) != null) {
                number++;
                if (number == 1 || line.isBlank()) {
                    continue;
                }
                // one bad line must not lose the whole file
                try {
                    T entity = codec.fromFields(CsvUtil.parse(line));
                    items.put(idOf.apply(entity), entity);
                } catch (RuntimeException e) {
                    warn.accept("Warning: skipped bad line " + number + " in " + file.getFileName() + " (" + e.getMessage() + ")");
                }
            }
        } catch (NoSuchFileException e) {
            // first run: the file does not exist yet, start empty
        } catch (IOException e) {
            throw new StorageException("Cannot read " + file, e);
        }
    }

    @Override
    public T save(T entity) {
        items.put(idOf.apply(entity), entity);
        dirty.set(true);
        return entity;
    }

    @Override
    public Optional<T> findById(ID id) {
        return Optional.ofNullable(items.get(id));
    }

    @Override
    public List<T> findAll() {
        return items.values().stream()
                .sorted(Comparator.comparing(idOf))
                .toList();
    }

    @Override
    public boolean deleteById(ID id) {
        boolean removed = items.remove(id) != null;
        if (removed) {
            dirty.set(true);
        }
        return removed;
    }

    @Override
    // synchronized: auto-save and exit must not write the same file at once
    public synchronized void flush() {
        // reset the flag BEFORE writing, so a change made during the write is saved next time
        if (!dirty.getAndSet(false)) {
            return;
        }
        List<String> lines = new ArrayList<>();
        lines.add(CsvUtil.format(codec.header()));
        for (T entity : findAll()) {
            lines.add(CsvUtil.format(codec.toFields(entity)));
        }
        try {
            SafeFile.write(file, lines);
        } catch (IOException e) {
            // write failed: keep the changes marked as unsaved so it is retried
            dirty.set(true);
            throw new StorageException("Cannot write " + file, e);
        }
    }
}