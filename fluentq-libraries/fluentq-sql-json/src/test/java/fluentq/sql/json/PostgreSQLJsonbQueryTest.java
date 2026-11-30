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

import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;

@Tag("fluentq.core.testutil.PostgreSQL")
class PostgreSQLJsonbQueryTest extends AbstractJsonQueryTest {

  static Connection openPostgreSQLConnection() throws SQLException {
    return DriverManager.getConnection(
        url("postgresql", "jdbc:postgresql://localhost:5432/fluentq"), "fluentq", "fluentq");
  }

  @Override
  protected Connection connect() throws SQLException {
    return openPostgreSQLConnection();
  }

  @Override
  protected SQLTemplates createTemplates() {
    return buildWithOnlyJsonExtension(PostgreSQLTemplates.builder());
  }

  @Override
  protected void recreateJsonDocumentTable(Connection connection) throws SQLException {
    recreateTable(connection, "bigint", "jsonb");
  }
}
