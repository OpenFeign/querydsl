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

import com.querydsl.codegen.EntityType;
import com.querydsl.codegen.Property;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.codegen.SchemaTableSerializer;
import com.querydsl.sql.codegen.TableMetadataReader;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Reads vector dimensions, which JDBC metadata does not report, for {@code querydsl-sql-schema}
 * declarations.
 */
final class VectorDimensionReader implements TableMetadataReader {

  private static final Pattern DIMENSIONS = Pattern.compile("\\((\\d+)");

  @Override
  public void read(
      DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException {
    if (entityType.getProperties().stream()
        .noneMatch(property -> property.getData().containsKey(SchemaTableSerializer.TYPE_NAME))) {
      return;
    }
    var product = md.getDatabaseProductName().toLowerCase(Locale.ROOT);
    Map<String, Integer> dimensions = new HashMap<>();
    if (product.contains("postgresql")) {
      try (var statement =
          md.getConnection()
              .prepareStatement(
                  "select a.attname, a.atttypmod from pg_attribute a"
                      + " join pg_class c on c.oid = a.attrelid"
                      + " join pg_namespace n on n.oid = c.relnamespace"
                      + " join pg_type t on t.oid = a.atttypid"
                      + " where c.relname = ? and n.nspname = coalesce(cast(? as text),"
                      + " current_schema()) and t.typname = 'vector' and a.attnum > 0")) {
        statement.setString(1, table);
        statement.setString(2, schema);
        try (var rows = statement.executeQuery()) {
          while (rows.next()) {
            dimensions.put(rows.getString(1), rows.getInt(2));
          }
        }
      }
    } else if (product.contains("mysql") || product.contains("mariadb")) {
      try (var statement =
          md.getConnection()
              .prepareStatement(
                  "select column_name, column_type from information_schema.columns"
                      + " where table_schema = coalesce(?, database()) and table_name = ?"
                      + " and data_type = 'vector'")) {
        statement.setString(1, catalog != null ? catalog : schema);
        statement.setString(2, table);
        try (var rows = statement.executeQuery()) {
          while (rows.next()) {
            var matcher = DIMENSIONS.matcher(rows.getString(2));
            if (matcher.find()) {
              dimensions.put(rows.getString(1), Integer.parseInt(matcher.group(1)));
            }
          }
        }
      }
    }
    for (Property property : entityType.getProperties()) {
      var column = (ColumnMetadata) property.getData().get("COLUMN");
      if (column != null && dimensions.containsKey(column.getName())) {
        property.getData().put(SchemaTableSerializer.COLUMN_SIZE, dimensions.get(column.getName()));
      }
    }
  }
}
