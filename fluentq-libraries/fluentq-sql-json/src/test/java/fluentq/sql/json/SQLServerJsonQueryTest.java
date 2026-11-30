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
package fluentq.sql.json;

import static fluentq.sql.json.JsonDialects.buildWithOnlyJsonExtension;

import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Tag;

@Tag("fluentq.core.testutil.SQLServer")
class SQLServerJsonQueryTest extends AbstractJsonQueryTest {

  @Override
  protected Connection connect() throws SQLException {
    return DriverManager.getConnection(
        url(
            "sqlserver",
            "jdbc:sqlserver://localhost:1433;databaseName=tempdb;trustServerCertificate=true"),
        "sa",
        "Password1!");
  }

  @Override
  protected SQLTemplates createTemplates() {
    return buildWithOnlyJsonExtension(SQLServer2012Templates.builder());
  }

  @Override
  protected void recreateJsonDocumentTable(Connection connection) throws SQLException {
    recreateTable(connection, "bigint", "json");
  }

  @Override
  protected Set<JsonOps> unsupportedOperators() {
    return EnumSet.of(JsonOps.CONTAINS);
  }
}
