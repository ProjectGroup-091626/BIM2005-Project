package com.example.library.repo;

import java.util.List;
import java.util.function.Function;

/** Converts an entity to CSV fields and back. */
public interface CsvCodec<T> {
    List<String> header();
    List<String> toFields(T entity);
    T fromFields(List<String> fields);

    /** Creates a codec from a header and two functions. */
    static <T> CsvCodec<T> of(List<String> header, Function<T, List<String>> writer, Function<List<String>, T> reader) {
        return new CsvCodec<>() {
            @Override
            public List<String> header() {
                return header;
            }

            @Override
            public List<String> toFields(T entity) {
                return writer.apply(entity);
            }

            @Override
            public T fromFields(List<String> fields) {
                return reader.apply(fields);
            }
        };
    }
}