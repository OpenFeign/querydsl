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
package com.querydsl.sql.cockroachdb;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.postgresql.AbstractPostgreSQLQuery;
import java.sql.Connection;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * {@code CockroachDBQuery} provides CockroachDB related extensions to SQLQuery.
 *
 * @param <T> the result type
 */
public class CockroachDBQuery<T> extends AbstractPostgreSQLQuery<T, CockroachDBQuery<T>> {

  private static final String AS_OF_SYSTEM_TIME = "\nas of system time ";

  public CockroachDBQuery(Connection conn) {
    this(conn, new Configuration(CockroachDBTemplates.DEFAULT), new DefaultQueryMetadata());
  }

  public CockroachDBQuery(Connection conn, SQLTemplates templates) {
    this(conn, new Configuration(templates), new DefaultQueryMetadata());
  }

  public CockroachDBQuery(Connection conn, Configuration configuration) {
    this(conn, configuration, new DefaultQueryMetadata());
  }

  public CockroachDBQuery(Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public CockroachDBQuery(
      Supplier<Connection> connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }

  public CockroachDBQuery(Supplier<Connection> connProvider, Configuration configuration) {
    super(connProvider, configuration, new DefaultQueryMetadata());
  }

  /**
   * Reads historical data with {@code AS OF SYSTEM TIME}. CockroachDB only accepts constants here,
   * so the value is inlined as a string literal.
   *
   * @param time a timestamp such as {@code 2026-01-01 10:00:00} or an interval relative to now such
   *     as {@code -10s}
   * @return the current object
   */
  public CockroachDBQuery<T> asOfSystemTime(String time) {
    return addFlag(
        Position.BEFORE_FILTERS, AS_OF_SYSTEM_TIME + "'" + time.replace("'", "''") + "'");
  }

  /**
   * Reads historical data with {@code AS OF SYSTEM TIME} at the given instant.
   *
   * @param time point in time to read at
   * @return the current object
   */
  public CockroachDBQuery<T> asOfSystemTime(Instant time) {
    return asOfSystemTime(time.toString());
  }

  /**
   * Reads at {@code follower_read_timestamp()}, the most recent time a follower replica can serve.
   *
   * @return the current object
   */
  public CockroachDBQuery<T> followerRead() {
    return addFlag(Position.BEFORE_FILTERS, AS_OF_SYSTEM_TIME + "follower_read_timestamp()");
  }

  @Override
  public CockroachDBQuery<T> clone(Connection conn) {
    var q = new CockroachDBQuery<T>(conn, getConfiguration(), getMetadata().clone());
    q.clone(this);
    return q;
  }

  @Override
  public <U> CockroachDBQuery<U> select(Expression<U> expr) {
    queryMixin.setProjection(expr);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (CockroachDBQuery<U>) this;
    return newType;
  }

  @Override
  public CockroachDBQuery<Tuple> select(Expression<?>... exprs) {
    queryMixin.setProjection(exprs);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (CockroachDBQuery<Tuple>) this;
    return newType;
  }
}
