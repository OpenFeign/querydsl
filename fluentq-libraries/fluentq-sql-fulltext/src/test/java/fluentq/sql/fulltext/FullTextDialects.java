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

  static SQLTemplates fullText(SQLTemplates.Builder builder) {
    return builder.withoutExtensions().with(new FullTextTemplatesExtension()).build();
  }

  static SQLTemplates plain(SQLTemplates.Builder builder) {
    return builder.withoutExtensions().build();
  }

  static SQLTemplates postgreSQL() {
    return fullText(PostgreSQLTemplates.builder());
  }

  static SQLTemplates mySQL() {
    return fullText(MySQLTemplates.builder());
  }

  static SQLTemplates mariaDB() {
    return fullText(MariaDBTemplates.builder());
  }

  static SQLTemplates sqlServer() {
    return fullText(SQLServer2012Templates.builder());
  }

  static SQLTemplates sqlite() {
    return fullText(SQLiteTemplates.builder());
  }
}
