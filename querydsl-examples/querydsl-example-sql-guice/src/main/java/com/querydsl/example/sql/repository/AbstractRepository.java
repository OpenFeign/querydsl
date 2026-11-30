package com.querydsl.example.sql.repository;

import com.querydsl.example.sql.guice.ConnectionContext;
import fluentq.core.types.Expression;
import fluentq.sql.Configuration;
import fluentq.sql.RelationalPath;
import fluentq.sql.SQLQuery;
import fluentq.sql.dml.SQLDeleteClause;
import fluentq.sql.dml.SQLInsertClause;
import fluentq.sql.dml.SQLUpdateClause;
import jakarta.inject.Inject;
import java.sql.Connection;
import javax.sql.DataSource;

public abstract class AbstractRepository {
  @Inject private Configuration configuration;

  @Inject private ConnectionContext context;

  @Inject private DataSource datasource;

  private Connection getConnection() {
    return context.getConnection();
  }

  protected <T> SQLQuery<T> selectFrom(RelationalPath<T> entity) {
    return select(entity).from(entity);
  }

  protected <T> SQLQuery<T> select(Expression<T> entity) {
    return new SQLQuery<Void>(getConnection(), configuration).select(entity);
  }

  protected SQLInsertClause insert(RelationalPath<?> path) {
    return new SQLInsertClause(getConnection(), configuration, path);
  }

  protected SQLUpdateClause update(RelationalPath<?> path) {
    return new SQLUpdateClause(getConnection(), configuration, path);
  }

  protected SQLDeleteClause delete(RelationalPath<?> path) {
    return new SQLDeleteClause(getConnection(), configuration, path);
  }
}
