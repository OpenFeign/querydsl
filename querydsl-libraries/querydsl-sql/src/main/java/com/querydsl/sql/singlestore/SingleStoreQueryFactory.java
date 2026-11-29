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
package com.querydsl.sql.singlestore;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.AbstractSQLQueryFactory;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SingleStoreTemplates;
import com.querydsl.sql.dml.SQLInsertClause;
import com.querydsl.sql.mysql.MySQLReplaceClause;
import java.sql.Connection;
import java.util.function.Supplier;

/** SingleStore specific implementation of SQLQueryFactory */
public class SingleStoreQueryFactory extends AbstractSQLQueryFactory<SingleStoreQuery<?>> {

  public SingleStoreQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public SingleStoreQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new SingleStoreTemplates()), connection);
  }

  public SingleStoreQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }

  /**
   * Create a INSERT IGNORE INTO clause
   *
   * @param entity table to insert to
   * @return insert clause
   */
  public SQLInsertClause insertIgnore(RelationalPath<?> entity) {
    var insert = insert(entity);
    insert.addFlag(Position.START_OVERRIDE, "insert ignore into ");
    return insert;
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clause clause
   * @return insert clause
   */
  public SQLInsertClause insertOnDuplicateKeyUpdate(RelationalPath<?> entity, String clause) {
    var insert = insert(entity);
    insert.addFlag(Position.END, " on duplicate key update " + clause);
    return insert;
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clause clause
   * @return insert clause
   */
  public SQLInsertClause insertOnDuplicateKeyUpdate(
      RelationalPath<?> entity, Expression<?> clause) {
    var insert = insert(entity);
    insert.addFlag(
        Position.END,
        ExpressionUtils.template(String.class, " on duplicate key update {0}", clause));
    return insert;
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clauses clauses
   * @return insert clause
   */
  public SQLInsertClause insertOnDuplicateKeyUpdate(
      RelationalPath<?> entity, Expression<?>... clauses) {
    var insert = insert(entity);
    var flag = new StringBuilder(" on duplicate key update ");
    for (var i = 0; i < clauses.length; i++) {
      flag.append(i > 0 ? ", " : "").append("{").append(i).append("}");
    }
    insert.addFlag(Position.END, ExpressionUtils.template(String.class, flag.toString(), clauses));
    return insert;
  }

  /**
   * Create a REPLACE INTO clause
   *
   * @param entity table to insert to
   * @return replace clause
   */
  public MySQLReplaceClause replace(RelationalPath<?> entity) {
    return new MySQLReplaceClause(connection.get(), configuration, entity);
  }

  @Override
  public SingleStoreQuery<?> query() {
    return new SingleStoreQuery<Void>(connection, configuration);
  }

  @Override
  public <T> SingleStoreQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  @Override
  public SingleStoreQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  @Override
  public <T> SingleStoreQuery<T> selectDistinct(Expression<T> expr) {
    return query().select(expr).distinct();
  }

  @Override
  public SingleStoreQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return query().select(exprs).distinct();
  }

  @Override
  public SingleStoreQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  @Override
  public SingleStoreQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  @Override
  public <T> SingleStoreQuery<T> selectFrom(RelationalPath<T> expr) {
    return select(expr).from(expr);
  }
}
