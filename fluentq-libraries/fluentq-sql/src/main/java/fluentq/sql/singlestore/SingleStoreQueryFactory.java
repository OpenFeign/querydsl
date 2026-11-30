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
package fluentq.sql.singlestore;

import fluentq.sql.Configuration;
import fluentq.sql.RelationalPath;
import fluentq.sql.SQLQueryFactory;
import fluentq.sql.SQLTemplates;
import fluentq.sql.SingleStoreTemplates;
import fluentq.sql.dml.SQLInsertClause;
import fluentq.sql.mysql.MySQLCompatibleQueryFactory;
import fluentq.sql.mysql.MySQLReplaceClause;
import java.sql.Connection;
import java.util.function.Supplier;

/** SingleStore specific implementation of SQLQueryFactory */
public class SingleStoreQueryFactory extends SQLQueryFactory
    implements MySQLCompatibleQueryFactory<SQLInsertClause> {

  public SingleStoreQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public SingleStoreQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new SingleStoreTemplates()), connection);
  }

  public SingleStoreQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }

  public MySQLReplaceClause replace(RelationalPath<?> entity) {
    return new MySQLReplaceClause(getConnection(), configuration, entity);
  }
}
