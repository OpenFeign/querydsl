/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.mysql;

import fluentq.core.Tuple;
import fluentq.core.types.Expression;
import fluentq.core.types.dsl.Expressions;
import fluentq.sql.AbstractSQLQueryFactory;
import fluentq.sql.Configuration;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.RelationalPath;
import fluentq.sql.SQLTemplates;
import fluentq.sql.dml.SQLInsertClause;
import java.sql.Connection;
import java.util.function.Supplier;

/**
 * MySQL specific implementation of SQLQueryFactory
 *
 * @author tiwe
 */
public class MySQLQueryFactory extends AbstractSQLQueryFactory<MySQLQuery<?>>
    implements MySQLCompatibleQueryFactory<SQLInsertClause> {

  public MySQLQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public MySQLQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new MySQLTemplates()), connection);
  }

  public MySQLQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }

  @Override
  public MySQLQuery<?> query() {
    return new MySQLQuery<Void>(connection, configuration);
  }

  public MySQLReplaceClause replace(RelationalPath<?> entity) {
    return new MySQLReplaceClause(getConnection(), configuration, entity);
  }

  @Override
  public <T> MySQLQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  @Override
  public MySQLQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  @Override
  public <T> MySQLQuery<T> selectDistinct(Expression<T> expr) {
    return query().select(expr).distinct();
  }

  @Override
  public MySQLQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return query().select(exprs).distinct();
  }

  @Override
  public MySQLQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  @Override
  public MySQLQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  @Override
  public <T> MySQLQuery<T> selectFrom(RelationalPath<T> expr) {
    return select(expr).from(expr);
  }
}
