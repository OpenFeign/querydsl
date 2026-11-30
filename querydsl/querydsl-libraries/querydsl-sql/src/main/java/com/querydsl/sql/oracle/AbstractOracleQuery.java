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
package com.querydsl.sql.oracle;

import com.querydsl.core.QueryMetadata;
import com.querydsl.sql.AbstractSQLQuery;
import com.querydsl.sql.Configuration;
import java.sql.Connection;
import java.util.function.Supplier;

@Deprecated(since = "8.0", forRemoval = true)
public abstract class AbstractOracleQuery<T, C extends AbstractOracleQuery<T, C>>
    extends AbstractSQLQuery<T, C> implements OracleQueryOps<C> {

  protected static final String CONNECT_BY = "\nconnect by ";

  protected static final String CONNECT_BY_NOCYCLE_PRIOR = "\nconnect by nocycle prior ";

  protected static final String CONNECT_BY_PRIOR = "\nconnect by prior ";

  protected static final String ORDER_SIBLINGS_BY = "\norder siblings by ";

  protected static final String START_WITH = "\nstart with ";

  public AbstractOracleQuery(Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public AbstractOracleQuery(
      Supplier<Connection> connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }
}
