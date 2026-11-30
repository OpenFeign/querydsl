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
package com.querydsl.sql.vector;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import com.querydsl.sql.schema.DeclaredIndex;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

abstract class AbstractVectorSchemaDatabaseTest {

  protected abstract Connection connect() throws SQLException;

  protected abstract DdlDialect getDialect();

  protected QEmbedding getTableUnderTest() {
    return QEmbedding.embedding;
  }

  protected void prepareDatabase(Connection connection) throws SQLException {}

  protected String getReportedTypePrefix() {
    return "vector";
  }

  protected String toMetadataIdentifier(String name) {
    return name;
  }

  @Test
  void createsVectorColumnAndIndex() throws SQLException {
    var ddl = DdlGenerator.of(getDialect());
    var table = getTableUnderTest();
    try (var connection = connect();
        var statement = connection.createStatement()) {
      prepareDatabase(connection);
      for (String sql : ddl.dropStatements(table)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(table)) {
        statement.execute(sql);
      }
      try {
        var metaData = connection.getMetaData();
        if (getReportedTypePrefix() != null) {
          try (var columns =
              metaData.getColumns(
                  connection.getCatalog(),
                  null,
                  toMetadataIdentifier("ddl_embedding"),
                  toMetadataIdentifier("vector"))) {
            assertThat(columns.next()).isTrue();
            assertThat(columns.getString("TYPE_NAME").toLowerCase(Locale.ROOT))
                .startsWith(getReportedTypePrefix());
          }
        }
        List<String> indexes = new ArrayList<>();
        try (var rs =
            metaData.getIndexInfo(
                connection.getCatalog(),
                null,
                toMetadataIdentifier("ddl_embedding"),
                false,
                false)) {
          while (rs.next()) {
            indexes.add(String.valueOf(rs.getString("INDEX_NAME")).toLowerCase(Locale.ROOT));
          }
        }
        assertThat(indexes)
            .containsAll(
                table.getDeclaration().getIndexes().stream().map(DeclaredIndex::name).toList());
      } finally {
        for (String sql : ddl.dropStatements(table)) {
          statement.execute(sql);
        }
      }
    }
  }
}
