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
package com.querydsl.sql.cockroachdb;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.AbstractSQLQuery;
import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.postgresql.PostgreSQLCommonQuery;
import java.sql.Connection;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * {@code CockroachDBQuery} provides CockroachDB related extensions to SQLQuery.
 *
 * @param <T> the result type
 */
@Deprecated
public class CockroachDBQuery<T> extends AbstractSQLQuery<T, CockroachDBQuery<T>>
    implements PostgreSQLCommonQuery<CockroachDBQuery<T>> {

  private static final String AS_OF_SYSTEM_TIME_CLAUSE = "\nas of system time {0s}";

  private QueryFlag asOfSystemTimeFlag;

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
   * Reads historical data with {@code AS OF SYSTEM TIME}, replacing any earlier AS OF clause.
   *
   * @param timestampOrInterval a timestamp such as {@code 2026-01-01 10:00:00} or an interval
   *     relative to now such as {@code -10s}
   * @return the current object
   */
  public CockroachDBQuery<T> asOfSystemTime(String timestampOrInterval) {
    var escaped = getConfiguration().getTemplates().escapeLiteral(timestampOrInterval);
    return replaceAsOfSystemTime("'" + escaped + "'");
  }

  /**
   * Reads historical data with {@code AS OF SYSTEM TIME} at the given instant, replacing any
   * earlier AS OF clause.
   *
   * @param readAtInstant point in time to read at
   * @return the current object
   */
  public CockroachDBQuery<T> asOfSystemTime(Instant readAtInstant) {
    return asOfSystemTime(readAtInstant.toString());
  }

  /**
   * Reads at {@code follower_read_timestamp()}, the most recent time a follower replica can serve,
   * replacing any earlier AS OF clause.
   *
   * @return the current object
   */
  public CockroachDBQuery<T> asOfFollowerReadTimestamp() {
    return replaceAsOfSystemTime("follower_read_timestamp()");
  }

  private CockroachDBQuery<T> replaceAsOfSystemTime(String sqlText) {
    if (asOfSystemTimeFlag != null) {
      queryMixin.removeFlag(asOfSystemTimeFlag);
    }
    asOfSystemTimeFlag =
        new QueryFlag(
            Position.BEFORE_FILTERS,
            ExpressionUtils.template(
                Object.class, AS_OF_SYSTEM_TIME_CLAUSE, Expressions.constant(sqlText)));
    return addFlag(asOfSystemTimeFlag);
  }

  @Override
  public CockroachDBQuery<T> clone(Connection conn) {
    var clonedQuery = new CockroachDBQuery<T>(conn, getConfiguration(), getMetadata().clone());
    clonedQuery.clone(this);
    clonedQuery.asOfSystemTimeFlag = asOfSystemTimeFlag;
    return clonedQuery;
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
