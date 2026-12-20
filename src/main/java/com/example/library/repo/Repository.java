package com.example.library.repo;

import java.util.List;
import java.util.Optional;

/**
 * Generic repository for one entity type. T is the entity, ID is its key.
 * Implemented by FileRepository (CSV) and JdbcRepository (database).
 */
public interface Repository<T, ID extends Comparable<ID>> {
    T save(T entity);
    Optional<T> findById(ID id);
    List<T> findAll();
    boolean deleteById(ID id);
    default void flush() { }
}