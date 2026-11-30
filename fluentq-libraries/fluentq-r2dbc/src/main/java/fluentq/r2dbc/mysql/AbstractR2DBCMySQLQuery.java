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
package fluentq.r2dbc.mysql;

import fluentq.core.QueryMetadata;
import fluentq.r2dbc.AbstractR2DBCQuery;
import fluentq.r2dbc.Configuration;
import fluentq.r2dbc.R2DBCConnectionProvider;
import fluentq.sql.mysql.MySQLQueryOps;
import io.r2dbc.spi.Connection;

@Deprecated(since = "8.0", forRemoval = true)
public abstract class AbstractR2DBCMySQLQuery<T, C extends AbstractR2DBCMySQLQuery<T, C>>
    extends AbstractR2DBCQuery<T, C> implements MySQLQueryOps<C> {

  protected static final String WITH_ROLLUP = "\nwith rollup ";

  protected static final String STRAIGHT_JOIN = "straight_join ";

  protected static final String SQL_SMALL_RESULT = "sql_small_result ";

  protected static final String SQL_NO_CACHE = "sql_no_cache ";

  protected static final String LOCK_IN_SHARE_MODE = "\nlock in share mode ";

  protected static final String HIGH_PRIORITY = "high_priority ";

  protected static final String SQL_CALC_FOUND_ROWS = "sql_calc_found_rows ";

  protected static final String SQL_CACHE = "sql_cache ";

  protected static final String SQL_BUFFER_RESULT = "sql_buffer_result ";

  protected static final String SQL_BIG_RESULT = "sql_big_result ";

  public AbstractR2DBCMySQLQuery(
      Connection conn, Configuration configuration, QueryMetadata metadata) {
    super(conn, configuration, metadata);
  }

  public AbstractR2DBCMySQLQuery(
      R2DBCConnectionProvider connProvider, Configuration configuration, QueryMetadata metadata) {
    super(connProvider, configuration, metadata);
  }
}
