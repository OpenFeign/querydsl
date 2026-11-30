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

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.AbstractSQLQueryFactory;
import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLTemplates;
import java.sql.Connection;
import java.util.function.Supplier;

/** CockroachDB specific implementation of SQLQueryFactory */
@Deprecated
public class CockroachDBQueryFactory extends AbstractSQLQueryFactory<CockroachDBQuery<?>> {

  public CockroachDBQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public CockroachDBQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new CockroachDBTemplates()), connection);
  }

  public CockroachDBQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }

  @Override
  public CockroachDBQuery<?> query() {
    return new CockroachDBQuery<Void>(connection, configuration);
  }

  public CockroachDBUpsertClause upsert(RelationalPath<?> path) {
    return new CockroachDBUpsertClause(connection, configuration, path);
  }

  @Override
  public <T> CockroachDBQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  @Override
  public CockroachDBQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  @Override
  public <T> CockroachDBQuery<T> selectDistinct(Expression<T> expr) {
    return query().select(expr).distinct();
  }

  @Override
  public CockroachDBQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return query().select(exprs).distinct();
  }

  @Override
  public CockroachDBQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  @Override
  public CockroachDBQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  @Override
  public <T> CockroachDBQuery<T> selectFrom(RelationalPath<T> expr) {
    return select(expr).from(expr);
  }
}
