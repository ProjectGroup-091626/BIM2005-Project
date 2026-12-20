package com.example.library.repo;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Database-based Repository. Uses PreparedStatement only. */
public final class JdbcRepository<T, ID extends Comparable<ID>> implements Repository<T, ID> {

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface Binder<T> {
        void bind(PreparedStatement ps, T entity) throws SQLException;
    }

    private final Database db;
    private final JdbcSql sql;
    private final RowMapper<T> mapper;
    private final Binder<T> binder;

    public JdbcRepository(Database db, JdbcSql sql, RowMapper<T> mapper, Binder<T> binder) {
        this.db = db;
        this.sql = sql;
        this.mapper = mapper;
        this.binder = binder;
    }

    @Override
    public T save(T entity) {
        synchronized (db) {
            try (PreparedStatement ps = db.connection().prepareStatement(sql.merge())) {
                binder.bind(ps, entity);
                ps.executeUpdate();
                return entity;
            } catch (SQLException e) {
                throw new StorageException("Cannot save record", e);
            }
        }
    }

    @Override
    public Optional<T> findById(ID id) {
        synchronized (db) {
            try (PreparedStatement ps = db.connection().prepareStatement(sql.selectById())) {
                ps.setObject(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(mapper.map(rs)) : Optional.empty();
                }
            } catch (SQLException e) {
                throw new StorageException("Cannot read record", e);
            }
        }
    }

    @Override
    public List<T> findAll() {
        synchronized (db) {
            try (PreparedStatement ps = db.connection().prepareStatement(sql.selectAll());
                 ResultSet rs = ps.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(mapper.map(rs));
                }
                return result;
            } catch (SQLException e) {
                throw new StorageException("Cannot list records", e);
            }
        }
    }

    @Override
    public boolean deleteById(ID id) {
        synchronized (db) {
            try (PreparedStatement ps = db.connection().prepareStatement(sql.delete())) {
                // bound as a value, never glued into the SQL text (SQL injection protection)
                ps.setObject(1, id);
                return ps.executeUpdate() > 0;
            } catch (SQLException e) {
                throw new StorageException("Cannot delete record", e);
            }
        }
    }
}