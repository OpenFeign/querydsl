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
package com.querydsl.sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.easymock.EasyMock;
import org.junit.jupiter.api.Test;

class SQLTemplatesRegistryTest {

  private final SQLTemplatesRegistry registry = new SQLTemplatesRegistry();

  @Test
  void mariaDBDriver() throws SQLException {
    assertThat(registry.getTemplates(metadata("MariaDB", "11.8.9-MariaDB-ubu2404")))
        .isInstanceOf(MariaDBTemplates.class);
  }

  @Test
  void mariaDBBehindMySQLDriver() throws SQLException {
    assertThat(registry.getTemplates(metadata("MySQL", "11.8.9-MariaDB-ubu2404")))
        .isInstanceOf(MariaDBTemplates.class);
  }

  @Test
  void mySQL() throws SQLException {
    assertThat(registry.getTemplates(metadata("MySQL", "8.4.6")))
        .isExactlyInstanceOf(MySQLTemplates.class);
  }

  @Test
  void postgreSQLWithoutConnection() throws SQLException {
    assertThat(registry.getTemplates(metadata("PostgreSQL", "16.4")))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  @Test
  void postgreSQL() throws SQLException {
    assertThat(registry.getTemplates(postgresMetadata("PostgreSQL 16.4 on x86_64-pc-linux-gnu")))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  @Test
  void cockroachDB() throws SQLException {
    assertThat(registry.getTemplates(postgresMetadata("CockroachDB CCL v26.2.12 (x86_64)")))
        .isInstanceOf(CockroachDBTemplates.class);
  }

  @Test
  void postgreSQLWhenVersionProbeFails() throws SQLException {
    Connection connection = EasyMock.createNiceMock(Connection.class);
    EasyMock.expect(connection.createStatement()).andThrow(new SQLException("closed"));
    EasyMock.replay(connection);
    assertThat(registry.getTemplates(metadata("PostgreSQL", "13.0.0", connection)))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  private static DatabaseMetaData postgresMetadata(String version) throws SQLException {
    ResultSet rs = EasyMock.createNiceMock(ResultSet.class);
    EasyMock.expect(rs.next()).andReturn(true);
    EasyMock.expect(rs.getString(1)).andReturn(version);
    Statement stmt = EasyMock.createNiceMock(Statement.class);
    EasyMock.expect(stmt.executeQuery("select version()")).andReturn(rs);
    Connection connection = EasyMock.createNiceMock(Connection.class);
    EasyMock.expect(connection.createStatement()).andReturn(stmt);
    EasyMock.replay(rs, stmt, connection);
    return metadata("PostgreSQL", "13.0.0", connection);
  }

  private static DatabaseMetaData metadata(
      String productName, String productVersion, Connection connection) throws SQLException {
    DatabaseMetaData metadata = EasyMock.createNiceMock(DatabaseMetaData.class);
    EasyMock.expect(metadata.getDatabaseProductName()).andReturn(productName).anyTimes();
    EasyMock.expect(metadata.getDatabaseProductVersion()).andReturn(productVersion).anyTimes();
    EasyMock.expect(metadata.getConnection()).andReturn(connection).anyTimes();
    EasyMock.replay(metadata);
    return metadata;
  }

  private static DatabaseMetaData metadata(String productName, String productVersion)
      throws SQLException {
    DatabaseMetaData metadata = EasyMock.createNiceMock(DatabaseMetaData.class);
    EasyMock.expect(metadata.getDatabaseProductName()).andReturn(productName).anyTimes();
    EasyMock.expect(metadata.getDatabaseProductVersion()).andReturn(productVersion).anyTimes();
    EasyMock.replay(metadata);
    return metadata;
  }
}
