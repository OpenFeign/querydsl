/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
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
package com.querydsl.sql.schema;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;

@Tag("com.querydsl.core.testutil.Turso")
class TursoSchemaTest extends AbstractSchemaDatabaseTest {

  @Override
  protected Connection connect() throws SQLException {
    var connection = DriverManager.getConnection("jdbc:turso:target/schema-ddl-turso.db");
    try (var statement = connection.createStatement()) {
      statement.execute("pragma foreign_keys = on");
    }
    return connection;
  }

  @Override
  protected DdlDialect getDialect() {
    return DdlDialect.TURSO;
  }

  @Override
  protected boolean supportsGeneratedKeys() {
    return false;
  }

  @Override
  protected boolean supportsMetadataChecks() {
    return false;
  }

  @Override
  protected boolean supportsRowProjection() {
    return false;
  }
}
