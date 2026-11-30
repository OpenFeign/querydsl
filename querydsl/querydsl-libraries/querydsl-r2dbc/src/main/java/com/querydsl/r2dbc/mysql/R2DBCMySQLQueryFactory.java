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
package com.querydsl.r2dbc.mysql;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.r2dbc.AbstractR2DBCQueryFactory;
import com.querydsl.r2dbc.Configuration;
import com.querydsl.r2dbc.MySQLTemplates;
import com.querydsl.r2dbc.R2DBCConnectionProvider;
import com.querydsl.r2dbc.SQLTemplates;
import com.querydsl.r2dbc.dml.R2DBCInsertClause;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.mysql.MySQLCompatibleQueryFactory;

/**
 * MySQL specific implementation of SQLQueryFactory
 *
 * @author mc_fish
 */
@Deprecated
public class R2DBCMySQLQueryFactory extends AbstractR2DBCQueryFactory<R2DBCMySQLQuery<?>>
    implements MySQLCompatibleQueryFactory<R2DBCInsertClause> {

  public R2DBCMySQLQueryFactory(Configuration configuration, R2DBCConnectionProvider connection) {
    super(configuration, connection);
  }

  public R2DBCMySQLQueryFactory(R2DBCConnectionProvider connection) {
    this(new Configuration(new MySQLTemplates()), connection);
  }

  public R2DBCMySQLQueryFactory(SQLTemplates templates, R2DBCConnectionProvider connection) {
    this(new Configuration(templates), connection);
  }

  @Override
  public R2DBCMySQLQuery<?> query() {
    return new R2DBCMySQLQuery<Void>(connection, configuration);
  }

  @Override
  public <T> R2DBCMySQLQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  @Override
  public R2DBCMySQLQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  @Override
  public <T> R2DBCMySQLQuery<T> selectDistinct(Expression<T> expr) {
    return query().select(expr).distinct();
  }

  @Override
  public R2DBCMySQLQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return query().select(exprs).distinct();
  }

  @Override
  public R2DBCMySQLQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  @Override
  public R2DBCMySQLQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  @Override
  public <T> R2DBCMySQLQuery<T> selectFrom(RelationalPath<T> expr) {
    return select(expr).from(expr);
  }
}
