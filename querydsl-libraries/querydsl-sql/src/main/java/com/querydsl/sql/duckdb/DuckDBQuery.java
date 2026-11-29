/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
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

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryException;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Predicate;
import com.querydsl.sql.AbstractSQLQuery;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.DuckDBTemplates;
import com.querydsl.sql.SQLOps;
import com.querydsl.sql.SQLTemplates;
import java.sql.Connection;
import java.util.function.Supplier;

/**
 * {@code DuckDBQuery} provides DuckDB related extensions to SQLQuery
 *
 * <p>DuckDB uses optimistic concurrency control and has no row locks, so {@link #forUpdate()} and
 * {@link #forShare()} are rejected.
 *
 * @param <T> result type
 */
public class DuckDBQuery<T> extends AbstractSQLQuery<T, DuckDBQuery<T>> {

  public DuckDBQuery(Connection conn) {
    this(conn, new Configuration(DuckDBTemplates.DEFAULT), new DefaultQueryMetadata());
  }

  public DuckDBQuery(Connection conn, SQLTemplates templates) {
    this(conn, new Configuration(templates), new DefaultQueryMetadata());
  }

  public DuckDBQuery(Connection conn, Configuration configuration) {
    this(conn, configuration, new DefaultQueryMetadata());
  }

  public DuckDBQuery(Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public DuckDBQuery(Supplier<Connection> connProvider, Configuration configuration) {
    super(connProvider, configuration, new DefaultQueryMetadata());
  }

  public DuckDBQuery(
      Supplier<Connection> connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }

  /**
   * Adds a QUALIFY filter, evaluated after window functions
   *
   * @param predicate qualify expression
   * @return the current object
   */
  public DuckDBQuery<T> qualify(Predicate predicate) {
    predicate = ExpressionUtils.predicate(SQLOps.QUALIFY, predicate);
    return queryMixin.addFlag(new QueryFlag(QueryFlag.Position.BEFORE_ORDER, predicate));
  }

  /**
   * Not supported, DuckDB has no row level locking
   *
   * @throws QueryException always
   * @deprecated DuckDB has no row level locking
   */
  @Deprecated
  @Override
  public DuckDBQuery<T> forUpdate() {
    throw new QueryException("DuckDB does not support FOR UPDATE");
  }

  /**
   * Not supported, DuckDB has no row level locking
   *
   * @throws QueryException always
   * @deprecated DuckDB has no row level locking
   */
  @Deprecated
  @Override
  public DuckDBQuery<T> forShare() {
    return forShare(false);
  }

  /**
   * Not supported, DuckDB has no row level locking
   *
   * @param fallbackToForUpdate ignored, FOR UPDATE is not supported either
   * @throws QueryException always
   * @deprecated DuckDB has no row level locking
   */
  @Deprecated
  @Override
  public DuckDBQuery<T> forShare(boolean fallbackToForUpdate) {
    throw new QueryException("DuckDB does not support FOR SHARE");
  }

  @Override
  public DuckDBQuery<T> clone(Connection conn) {
    var q = new DuckDBQuery<T>(conn, getConfiguration(), getMetadata().clone());
    q.clone(this);
    return q;
  }

  @Override
  public <U> DuckDBQuery<U> select(Expression<U> expr) {
    queryMixin.setProjection(expr);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (DuckDBQuery<U>) this;
    return newType;
  }

  @Override
  public DuckDBQuery<Tuple> select(Expression<?>... exprs) {
    queryMixin.setProjection(exprs);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (DuckDBQuery<Tuple>) this;
    return newType;
  }
}
