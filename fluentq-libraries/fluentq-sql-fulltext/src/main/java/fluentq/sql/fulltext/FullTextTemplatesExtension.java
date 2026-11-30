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
package fluentq.sql.fulltext;

import com.google.auto.service.AutoService;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SQLiteTemplates;
import fluentq.sql.SingleStoreTemplates;

/**
 * Adds the {@link FullTextOps} patterns and the {@code tsvector} type to the supported dialects.
 */
@AutoService(SQLTemplatesExtension.class)
public final class FullTextTemplatesExtension implements SQLTemplatesExtension {

  @Override
  public void register(Registry registry) {
    registry
        .registerDialect(
            PostgreSQLTemplates.class,
            c ->
                c.addCustomType(TsVectorType.DEFAULT)
                    .add(FullTextSqlPatterns.createPostgreSQLOperatorTemplates()))
        .excludeDialect(CockroachDBTemplates.class)
        .registerDialect(
            MySQLTemplates.class, c -> c.add(FullTextSqlPatterns.createMySQLOperatorTemplates()))
        .registerDialect(
            MariaDBTemplates.class, c -> c.add(FullTextSqlPatterns.createMySQLOperatorTemplates()))
        .excludeDialect(SingleStoreTemplates.class)
        .registerDialect(
            SQLiteTemplates.class, c -> c.add(FullTextSqlPatterns.createSQLiteOperatorTemplates()))
        .registerDialect(
            SQLServer2012Templates.class,
            c -> c.add(FullTextSqlPatterns.createSQLServerOperatorTemplates()));
  }
}
