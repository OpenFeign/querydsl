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
package io.github.openfeign.querydsl.sql.json;

import static io.github.openfeign.querydsl.sql.json.QJsonRecord.jsonRecord;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import org.junit.jupiter.api.Test;

abstract class AbstractJsonSchemaDatabaseTest {

  protected abstract Connection connect() throws SQLException;

  protected abstract DdlDialect getDialect();

  protected abstract String getReportedJsonbType();

  protected String toMetadataIdentifier(String name) {
    return name;
  }

  @Test
  void createsJsonColumnsThatAcceptDocuments() throws SQLException {
    var ddl = DdlGenerator.of(getDialect());
    try (var connection = connect();
        var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(jsonRecord)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(jsonRecord)) {
        statement.execute(sql);
      }
      try {
        if (getReportedJsonbType() != null) {
          try (var columns =
              connection
                  .getMetaData()
                  .getColumns(
                      connection.getCatalog(),
                      null,
                      toMetadataIdentifier("ddl_json_record"),
                      toMetadataIdentifier("data"))) {
            assertThat(columns.next()).isTrue();
            assertThat(columns.getString("TYPE_NAME").toLowerCase(Locale.ROOT))
                .isEqualTo(getReportedJsonbType());
          }
        }
        statement.execute("insert into ddl_json_record (id, data) values (1, '{\"gift\": true}')");
        try (var rows = statement.executeQuery("select count(*) from ddl_json_record")) {
          assertThat(rows.next()).isTrue();
          assertThat(rows.getInt(1)).isOne();
        }
      } finally {
        for (String sql : ddl.dropStatements(jsonRecord)) {
          statement.execute(sql);
        }
      }
    }
  }
}
