package com.example.library.service;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;

//It is a small, thread-safe counter class that generates unique IDs for records
public final class IdGenerator {
    private final AtomicInteger counter;
    //AtomicInteger -> even if two threads ask for a new ID at the exact same moment, they can never receive the same number

    public IdGenerator(int lastUsedId) {
        this.counter = new AtomicInteger(lastUsedId);
    }

    public static <T> IdGenerator after(List<T> existing, ToIntFunction<T> idOf) {
        int max = existing.stream().mapToInt(idOf).max().orElse(0);
        return new IdGenerator(max);
    }

    public int next() {
        return counter.incrementAndGet(); //reads, adds and writes as one atomic step
    }

}
