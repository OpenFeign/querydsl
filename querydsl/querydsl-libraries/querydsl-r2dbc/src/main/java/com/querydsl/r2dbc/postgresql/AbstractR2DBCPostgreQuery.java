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
package com.querydsl.r2dbc.postgresql;

import com.querydsl.core.QueryMetadata;
import com.querydsl.r2dbc.AbstractR2DBCQuery;
import com.querydsl.r2dbc.Configuration;
import com.querydsl.r2dbc.R2DBCConnectionProvider;
import com.querydsl.sql.postgresql.PostgreSQLQueryOps;
import io.r2dbc.spi.Connection;

@Deprecated(since = "8.0", forRemoval = true)
public abstract class AbstractR2DBCPostgreQuery<T, C extends AbstractR2DBCPostgreQuery<T, C>>
    extends AbstractR2DBCQuery<T, C> implements PostgreSQLQueryOps<C> {
  public AbstractR2DBCPostgreQuery(
      Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public AbstractR2DBCPostgreQuery(
      R2DBCConnectionProvider connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }
}
