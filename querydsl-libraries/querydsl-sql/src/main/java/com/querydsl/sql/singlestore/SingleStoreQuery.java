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

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryException;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.sql.AbstractSQLQuery;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SingleStoreTemplates;
import java.sql.Connection;
import java.util.function.Supplier;

/**
 * {@code SingleStoreQuery} is a query for SingleStore. It does not offer the MySQL query hints of
 * {@code MySQLQuery}, which SingleStore does not support.
 *
 * @param <T> the result type
 */
public class SingleStoreQuery<T> extends AbstractSQLQuery<T, SingleStoreQuery<T>> {

  public SingleStoreQuery(Connection conn) {
    this(conn, new Configuration(SingleStoreTemplates.DEFAULT), new DefaultQueryMetadata());
  }

  public SingleStoreQuery(Connection conn, SQLTemplates templates) {
    this(conn, new Configuration(templates), new DefaultQueryMetadata());
  }

  public SingleStoreQuery(Connection conn, Configuration configuration) {
    this(conn, configuration, new DefaultQueryMetadata());
  }

  public SingleStoreQuery(Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public SingleStoreQuery(
      Supplier<Connection> connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }

  public SingleStoreQuery(Supplier<Connection> connProvider, Configuration configuration) {
    super(connProvider, configuration, new DefaultQueryMetadata());
  }

  /**
   * @deprecated SingleStore has no shared row locks, this always throws; use {@link #forUpdate()}
   *     or {@link #forShare(boolean)}
   */
  @Deprecated
  @Override
  public SingleStoreQuery<T> forShare() {
    throw new QueryException("SingleStore does not support FOR SHARE, use forUpdate()");
  }

  @Override
  public SingleStoreQuery<T> clone(Connection conn) {
    var q = new SingleStoreQuery<T>(conn, getConfiguration(), getMetadata().clone());
    q.clone(this);
    return q;
  }

  @Override
  public <U> SingleStoreQuery<U> select(Expression<U> expr) {
    queryMixin.setProjection(expr);

    @SuppressWarnings("unchecked")
    var res = (SingleStoreQuery<U>) this;
    return res;
  }

  @Override
  public SingleStoreQuery<Tuple> select(Expression<?>... exprs) {
    queryMixin.setProjection(exprs);

    @SuppressWarnings("unchecked")
    var res = (SingleStoreQuery<Tuple>) this;
    return res;
  }
}
