/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.sql.duckdb;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.AbstractSQLQueryFactory;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.DuckDBTemplates;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.dml.SQLInsertClause;
import java.sql.Connection;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** DuckDB specific implementation of SQLQueryFactory */
@Deprecated
public class DuckDBQueryFactory extends AbstractSQLQueryFactory<DuckDBQuery<?>> {

  public DuckDBQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public DuckDBQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new DuckDBTemplates()), connection);
  }

  public DuckDBQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }

  /**
   * Create a INSERT OR IGNORE INTO clause
   *
   * @param entity table to insert to
   * @return insert clause
   */
  public SQLInsertClause insertOrIgnore(RelationalPath<?> entity) {
    var insert = insert(entity);
    insert.addFlag(Position.START_OVERRIDE, "insert or ignore into ");
    return insert;
  }

  /**
   * Create a INSERT OR REPLACE INTO clause
   *
   * @param entity table to insert to
   * @return insert clause
   */
  public SQLInsertClause insertOrReplace(RelationalPath<?> entity) {
    var insert = insert(entity);
    insert.addFlag(Position.START_OVERRIDE, "insert or replace into ");
    return insert;
  }

  /**
   * Create a INSERT ... ON CONFLICT DO NOTHING clause
   *
   * @param entity table to insert to
   * @param conflictTarget columns of the unique or primary key, may be empty
   * @return insert clause
   */
  public SQLInsertClause insertOnConflictDoNothing(
      RelationalPath<?> entity, Path<?>... conflictTarget) {
    var insert = insert(entity);
    insert.addFlag(
        Position.END, buildOnConflictClause(Arrays.asList(conflictTarget)) + " do nothing");
    return insert;
  }

  /**
   * Create a INSERT ... ON CONFLICT DO UPDATE clause which overwrites the given columns with the
   * values of the row that was proposed for insertion
   *
   * @param entity table to insert to
   * @param conflictTarget columns of the unique or primary key, may be empty
   * @param columnsToOverwrite columns to update, at least one
   * @return insert clause
   * @throws IllegalArgumentException if no column to overwrite is given
   */
  public SQLInsertClause insertOnConflictDoUpdate(
      RelationalPath<?> entity,
      List<? extends Path<?>> conflictTarget,
      Path<?>... columnsToOverwrite) {
    if (columnsToOverwrite.length == 0) {
      throw new IllegalArgumentException("At least one column to overwrite is required");
    }
    var updateAssignments =
        Arrays.stream(columnsToOverwrite)
            .map(this::quoteColumnName)
            .map(quotedColumn -> quotedColumn + " = excluded." + quotedColumn)
            .collect(Collectors.joining(", "));
    var insert = insert(entity);
    insert.addFlag(
        Position.END,
        buildOnConflictClause(conflictTarget) + " do update set " + updateAssignments);
    return insert;
  }

  private String buildOnConflictClause(List<? extends Path<?>> conflictTarget) {
    if (conflictTarget.isEmpty()) {
      return "\non conflict";
    }
    return conflictTarget.stream()
        .map(this::quoteColumnName)
        .collect(Collectors.joining(", ", "\non conflict (", ")"));
  }

  private String quoteColumnName(Path<?> column) {
    return configuration.getTemplates().quoteIdentifier(ColumnMetadata.getName(column));
  }

  @Override
  public DuckDBQuery<?> query() {
    return new DuckDBQuery<Void>(connection, configuration);
  }

  @Override
  public <T> DuckDBQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  @Override
  public DuckDBQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  @Override
  public <T> DuckDBQuery<T> selectDistinct(Expression<T> expr) {
    return query().select(expr).distinct();
  }

  @Override
  public DuckDBQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return query().select(exprs).distinct();
  }

  @Override
  public DuckDBQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  @Override
  public DuckDBQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  @Override
  public <T> DuckDBQuery<T> selectFrom(RelationalPath<T> expr) {
    return select(expr).from(expr);
  }
}
