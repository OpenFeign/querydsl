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
package fluentq.sql.vector;

import static fluentq.sql.vector.VectorDialects.buildWithOnlyVectorExtension;

import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;

@Tag("fluentq.core.testutil.PostgreSQL")
class PostgreSQLVectorTest extends AbstractSQLVectorTest {

  static Connection openPgvectorConnection() throws SQLException {
    return DriverManager.getConnection(
        "jdbc:postgresql://localhost:5433/fluentq", "fluentq", "fluentq");
  }

  static void installVectorExtensionAndRecreateVectorDocumentTable(Connection connection)
      throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.execute("create extension if not exists vector");
      statement.execute("drop table if exists vector_document");
      statement.execute(
          "create table vector_document (id bigint primary key, title varchar(100), embedding"
              + " vector(3))");
    }
  }

  @Override
  protected Connection connect() throws SQLException {
    return openPgvectorConnection();
  }

  @Override
  protected SQLTemplates createTemplates() {
    return buildWithOnlyVectorExtension(PostgreSQLTemplates.builder());
  }

  @Override
  protected void recreateVectorDocumentTable(Connection connection) throws SQLException {
    installVectorExtensionAndRecreateVectorDocumentTable(connection);
  }
}
