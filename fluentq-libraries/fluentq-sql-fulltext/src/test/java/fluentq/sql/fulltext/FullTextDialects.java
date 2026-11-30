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

import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplates;
import fluentq.sql.SQLiteTemplates;

final class FullTextDialects {

  private FullTextDialects() {}

  static SQLTemplates buildWithOnlyFullTextExtension(SQLTemplates.Builder builder) {
    return builder
        .withoutDiscoveredExtensions()
        .withExtensions(new FullTextTemplatesExtension())
        .build();
  }

  static SQLTemplates buildWithoutExtensions(SQLTemplates.Builder builder) {
    return builder.withoutDiscoveredExtensions().build();
  }

  static SQLTemplates buildPostgreSQLFullTextTemplates() {
    return buildWithOnlyFullTextExtension(PostgreSQLTemplates.builder());
  }

  static SQLTemplates buildMySQLFullTextTemplates() {
    return buildWithOnlyFullTextExtension(MySQLTemplates.builder());
  }

  static SQLTemplates buildMariaDBFullTextTemplates() {
    return buildWithOnlyFullTextExtension(MariaDBTemplates.builder());
  }

  static SQLTemplates buildSQLServerFullTextTemplates() {
    return buildWithOnlyFullTextExtension(SQLServer2012Templates.builder());
  }

  static SQLTemplates buildSQLiteFullTextTemplates() {
    return buildWithOnlyFullTextExtension(SQLiteTemplates.builder());
  }
}
