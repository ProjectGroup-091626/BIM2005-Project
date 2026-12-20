package com.example.library.repo;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.function.Supplier;

/** Holds the shared JDBC connection and runs work in a transaction (commit or rollback). */
public final class Database implements AutoCloseable {
    private final Connection connection;
    private int depth = 0;

    public Database(String jdbcUrl) {
        try {
            this.connection = DriverManager.getConnection(jdbcUrl);
        } catch (SQLException e) {
            throw new StorageException("Cannot open database " + jdbcUrl, e);
        }
    }

    public Connection connection() {
        return connection;
    }

    /** Runs work in a transaction: commit on success, rollback on RuntimeException. */
    public synchronized <R> R inTransaction(Supplier<R> work) {
        // nested transactions join the outer one
        if (depth > 0) {
            return work.get();
        }
        depth++;
        try {
            connection.setAutoCommit(false);
            try {
                R result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException e) {
                // undo everything written so far, then rethrow so the user sees the message
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new StorageException("Transaction failed", e);
        } finally {
            depth--;
        }
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new StorageException("Cannot close database", e);
        }
    }
}