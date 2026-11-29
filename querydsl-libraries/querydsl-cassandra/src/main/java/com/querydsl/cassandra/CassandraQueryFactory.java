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
package com.querydsl.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;

/** Creates Cassandra queries and DML clauses bound to a {@link CqlSession}. */
public class CassandraQueryFactory {

  private final CqlSession session;

  private final CqlTemplates templates;

  public CassandraQueryFactory(CqlSession session) {
    this(session, CqlTemplates.DEFAULT);
  }

  public CassandraQueryFactory(CqlSession session, CqlTemplates templates) {
    this.session = session;
    this.templates = templates;
  }

  public CassandraQuery<?> query() {
    return new CassandraQuery<Void>(session, templates);
  }

  public <T> CassandraQuery<T> select(Expression<T> expression) {
    return query().select(expression);
  }

  public CassandraQuery<Tuple> select(Expression<?>... expressions) {
    return query().select(expressions);
  }

  public <T> CassandraQuery<T> selectFrom(CqlEntityPathBase<T> entity) {
    return select(entity).from(entity);
  }

  public <T> CassandraInsertClause<T> insert(CqlEntityPathBase<T> entity) {
    return new CassandraInsertClause<>(session, templates, entity);
  }

  public <T> CassandraUpdateClause<T> update(CqlEntityPathBase<T> entity) {
    return new CassandraUpdateClause<>(session, templates, entity);
  }

  public <T> CassandraDeleteClause<T> delete(CqlEntityPathBase<T> entity) {
    return new CassandraDeleteClause<>(session, templates, entity);
  }
}
