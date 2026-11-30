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
    assertThat(registry.getTemplates(mockMetadata("MariaDB", "11.8.9-MariaDB-ubu2404")))
        .isInstanceOf(MariaDBTemplates.class);
  }

  @Test
  void mariaDBBehindMySQLDriver() throws SQLException {
    assertThat(registry.getTemplates(mockMetadata("MySQL", "11.8.9-MariaDB-ubu2404")))
        .isInstanceOf(MariaDBTemplates.class);
  }

  @Test
  void mySQL() throws SQLException {
    assertThat(registry.getTemplates(mockMetadata("MySQL", "8.4.6")))
        .isExactlyInstanceOf(MySQLTemplates.class);
  }

  @Test
  void singleStore() throws SQLException {
    assertThat(registry.getTemplates(mockMetadata("SingleStore", "5.7.32")))
        .isInstanceOf(SingleStoreTemplates.class);
  }

  @Test
  void postgreSQLWithoutConnection() throws SQLException {
    assertThat(registry.getTemplates(mockMetadata("PostgreSQL", "16.4")))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  @Test
  void postgreSQLWhenVersionProbeReportsPostgreSQL() throws SQLException {
    assertThat(
            registry.getTemplates(
                mockPostgreSQLMetadata("PostgreSQL 16.4 on x86_64-pc-linux-gnu", true)))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  @Test
  void cockroachDBBehindPostgreSQLDriver() throws SQLException {
    assertThat(
            registry.getTemplates(
                mockPostgreSQLMetadata("CockroachDB CCL v26.2.12 (x86_64)", true)))
        .isExactlyInstanceOf(CockroachDBTemplates.class);
  }

  @Test
  void postgreSQLWhenConnectionIsNotAutoCommit() throws SQLException {
    assertThat(
            registry.getTemplates(
                mockPostgreSQLMetadata("CockroachDB CCL v26.2.12 (x86_64)", false)))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  @Test
  void postgreSQLWhenVersionProbeFails() throws SQLException {
    Connection failingConnection = EasyMock.createNiceMock(Connection.class);
    EasyMock.expect(failingConnection.getAutoCommit()).andReturn(true);
    EasyMock.expect(failingConnection.createStatement()).andThrow(new SQLException("closed"));
    EasyMock.replay(failingConnection);
    assertThat(registry.getTemplates(mockMetadata("PostgreSQL", "13.0.0", failingConnection)))
        .isExactlyInstanceOf(PostgreSQLTemplates.class);
  }

  private static DatabaseMetaData mockPostgreSQLMetadata(
      String selectVersionOutput, boolean autoCommit) throws SQLException {
    ResultSet resultSet = EasyMock.createNiceMock(ResultSet.class);
    EasyMock.expect(resultSet.next()).andReturn(true);
    EasyMock.expect(resultSet.getString(1)).andReturn(selectVersionOutput);
    Statement statement = EasyMock.createNiceMock(Statement.class);
    EasyMock.expect(statement.executeQuery("select version()")).andReturn(resultSet);
    Connection connection = EasyMock.createMock(Connection.class);
    EasyMock.expect(connection.getAutoCommit()).andReturn(autoCommit);
    if (autoCommit) {
      EasyMock.expect(connection.createStatement()).andReturn(statement);
    }
    EasyMock.replay(resultSet, statement, connection);
    return mockMetadata("PostgreSQL", "13.0.0", connection);
  }

  private static DatabaseMetaData mockMetadata(
      String productName, String productVersion, Connection connection) throws SQLException {
    DatabaseMetaData metadata = EasyMock.createNiceMock(DatabaseMetaData.class);
    EasyMock.expect(metadata.getDatabaseProductName()).andReturn(productName).anyTimes();
    EasyMock.expect(metadata.getDatabaseProductVersion()).andReturn(productVersion).anyTimes();
    EasyMock.expect(metadata.getConnection()).andReturn(connection).anyTimes();
    EasyMock.replay(metadata);
    return metadata;
  }

  private static DatabaseMetaData mockMetadata(String productName, String productVersion)
      throws SQLException {
    return mockMetadata(productName, productVersion, null);
  }
}
