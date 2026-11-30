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
package com.querydsl.sql.spatial;

import static com.querydsl.sql.spatial.QPlace.place;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;

abstract class AbstractSpatialSchemaDatabaseTest {

  protected abstract Connection connect() throws SQLException;

  protected abstract DdlDialect getDialect();

  protected abstract String getReportedPointType();

  protected String toMetadataIdentifier(String name) {
    return name;
  }

  protected String getPointSql() {
    return "ST_GeomFromText('POINT(1 2)', 4326)";
  }

  protected static String resolveUrl(String database, String defaultUrl) {
    return System.getProperty("querydsl.spatial." + database + ".url", defaultUrl);
  }

  @Test
  void createsGeometryColumnsAndSpatialIndex() throws SQLException {
    var ddl = DdlGenerator.of(getDialect());
    try (var connection = connect();
        var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(place)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(place)) {
        statement.execute(sql);
      }
      try {
        var metaData = connection.getMetaData();
        if (getReportedPointType() != null) {
          try (var columns =
              metaData.getColumns(
                  connection.getCatalog(),
                  null,
                  toMetadataIdentifier("ddl_place"),
                  toMetadataIdentifier("location"))) {
            assertThat(columns.next()).isTrue();
            assertThat(columns.getString("TYPE_NAME").toLowerCase(Locale.ROOT))
                .isEqualTo(getReportedPointType());
          }
        }
        List<String> indexes = new ArrayList<>();
        try (var rs =
            metaData.getIndexInfo(
                connection.getCatalog(), null, toMetadataIdentifier("ddl_place"), false, false)) {
          while (rs.next()) {
            indexes.add(String.valueOf(rs.getString("INDEX_NAME")).toLowerCase(Locale.ROOT));
          }
        }
        assertThat(indexes).contains("ix_ddl_place_location");
        statement.execute("insert into ddl_place (id, location) values (1, " + getPointSql() + ")");
        try (var rows = statement.executeQuery("select count(*) from ddl_place")) {
          assertThat(rows.next()).isTrue();
          assertThat(rows.getInt(1)).isOne();
        }
      } finally {
        for (String sql : ddl.dropStatements(place)) {
          statement.execute(sql);
        }
      }
    }
  }
}
