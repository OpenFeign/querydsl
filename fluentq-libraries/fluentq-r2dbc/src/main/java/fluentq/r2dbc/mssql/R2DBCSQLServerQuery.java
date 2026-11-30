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
package fluentq.r2dbc.mssql;

import fluentq.core.DefaultQueryMetadata;
import fluentq.core.QueryMetadata;
import fluentq.core.Tuple;
import fluentq.core.types.Expression;
import fluentq.r2dbc.AbstractR2DBCQuery;
import fluentq.r2dbc.Configuration;
import fluentq.r2dbc.R2DBCConnectionProvider;
import fluentq.r2dbc.SQLServerTemplates;
import fluentq.r2dbc.SQLTemplates;
import fluentq.sql.mssql.SQLServerCommonQuery;
import io.r2dbc.spi.Connection;

/**
 * {@code SQLServerQuery} provides SQL Server related extensions to SQLQuery
 *
 * <p>If you need to subtype this, use the base class instead.
 *
 * @param <T> result type
 * @author mc_fish
 */
public class R2DBCSQLServerQuery<T> extends AbstractR2DBCQuery<T, R2DBCSQLServerQuery<T>>
    implements SQLServerCommonQuery<R2DBCSQLServerQuery<T>> {

  public R2DBCSQLServerQuery(Connection conn) {
    this(conn, SQLServerTemplates.DEFAULT, new DefaultQueryMetadata());
  }

  public R2DBCSQLServerQuery(Connection conn, SQLTemplates templates) {
    this(conn, templates, new DefaultQueryMetadata());
  }

  protected R2DBCSQLServerQuery(Connection conn, SQLTemplates templates, QueryMetadata metadata) {
    super(conn, new Configuration(templates), metadata);
  }

  public R2DBCSQLServerQuery(Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public R2DBCSQLServerQuery(Connection conn, Configuration configuration) {
    super(conn, configuration, new DefaultQueryMetadata());
  }

  public R2DBCSQLServerQuery(
      R2DBCConnectionProvider connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }

  public R2DBCSQLServerQuery(R2DBCConnectionProvider connProvider, Configuration configuration) {
    super(connProvider, configuration, new DefaultQueryMetadata());
  }

  @Override
  public R2DBCSQLServerQuery<T> clone(Connection conn) {
    var q = new R2DBCSQLServerQuery<T>(conn, getConfiguration(), getMetadata().clone());
    q.clone(this);
    return q;
  }

  @Override
  public <U> R2DBCSQLServerQuery<U> select(Expression<U> expr) {
    queryMixin.setProjection(expr);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (R2DBCSQLServerQuery<U>) this;
    return newType;
  }

  @Override
  public R2DBCSQLServerQuery<Tuple> select(Expression<?>... exprs) {
    queryMixin.setProjection(exprs);
    @SuppressWarnings("unchecked") // This is the new type
    var newType = (R2DBCSQLServerQuery<Tuple>) this;
    return newType;
  }
}
