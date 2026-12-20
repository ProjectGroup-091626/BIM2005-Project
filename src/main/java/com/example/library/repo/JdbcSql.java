package com.example.library.repo;

/** The four constant SQL statements of one table. Values are always bound with "?" placeholders. */
public record JdbcSql(String selectAll, String selectById, String merge, String delete) { }