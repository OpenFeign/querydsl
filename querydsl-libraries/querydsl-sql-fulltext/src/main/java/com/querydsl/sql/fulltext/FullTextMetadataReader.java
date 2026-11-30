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
package com.querydsl.sql.fulltext;

import com.querydsl.codegen.EntityType;
import com.querydsl.codegen.Property;
import com.querydsl.codegen.utils.model.ClassType;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.codegen.AdditionalField;
import com.querydsl.sql.codegen.MetaDataSerializer;
import com.querydsl.sql.codegen.TableMetadataReader;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads MySQL and MariaDB {@code FULLTEXT} indexes, SQL Server full-text indexes and SQLite FTS5
 * tables, and adds the matching full-text fields to the query type
 */
final class FullTextMetadataReader implements TableMetadataReader {

  private static final Pattern FTS5 = Pattern.compile("(?i)\\busing\\s+fts5\\b");

  private static final ClassType FULL_TEXT_STRING_PATH = new ClassType(FullTextStringPath.class);

  @Override
  public void read(
      DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException {
    var product = md.getDatabaseProductName().toLowerCase(Locale.ROOT);
    if (product.contains("mysql") || product.contains("mariadb")) {
      readMySQLIndexes(md, catalog != null ? catalog : schema, table, entityType);
    } else if (product.contains("sql server")) {
      readSQLServerIndex(md, catalog, schema, table, entityType);
    } else if (product.contains("sqlite")) {
      readFts5Table(md, table, entityType);
    }
  }

  private static void readMySQLIndexes(
      DatabaseMetaData md, String database, String table, EntityType entityType)
      throws SQLException {
    Map<String, List<String>> indexColumns = new LinkedHashMap<>();
    try (var statement =
        md.getConnection()
            .prepareStatement(
                "select index_name, column_name from information_schema.statistics"
                    + " where table_schema = coalesce(?, database()) and table_name = ?"
                    + " and index_type = 'FULLTEXT' order by index_name, seq_in_index")) {
      statement.setString(1, database);
      statement.setString(2, table);
      try (var rows = statement.executeQuery()) {
        while (rows.next()) {
          indexColumns
              .computeIfAbsent(rows.getString(1), name -> new ArrayList<>())
              .add(rows.getString(2));
        }
      }
    }
    for (var index : indexColumns.entrySet()) {
      addField(
          entityType,
          FullTextIndex.class,
          fieldName(entityType, index.getKey()),
          propertyNames(entityType, index.getValue()));
    }
  }

  private static void readSQLServerIndex(
      DatabaseMetaData md, String catalog, String schema, String table, EntityType entityType)
      throws SQLException {
    var objectName = new StringBuilder();
    for (var part : new String[] {catalog, schema}) {
      if (part != null) {
        objectName.append(bracketQuoted(part)).append('.');
      }
    }
    objectName.append(bracketQuoted(table));
    List<String> columns = new ArrayList<>();
    try (var statement =
        md.getConnection()
            .prepareStatement(
                "select c.name from sys.fulltext_index_columns ic join sys.columns c"
                    + " on c.object_id = ic.object_id and c.column_id = ic.column_id"
                    + " where ic.object_id = object_id(?) order by ic.column_id")) {
      statement.setString(1, objectName.toString());
      try (var rows = statement.executeQuery()) {
        while (rows.next()) {
          columns.add(rows.getString(1));
        }
      }
    }
    if (!columns.isEmpty()) {
      columns.forEach(
          column ->
              property(entityType, column).ifPresent(FullTextMetadataReader::useFullTextPath));
      addField(
          entityType,
          SQLServerFullTextIndex.class,
          fieldName(entityType, "full_text_index"),
          "this, " + propertyNames(entityType, columns));
    }
  }

  private static void readFts5Table(DatabaseMetaData md, String table, EntityType entityType)
      throws SQLException {
    String sql = null;
    try (var statement =
        md.getConnection()
            .prepareStatement("select sql from sqlite_master where type = 'table' and name = ?")) {
      statement.setString(1, table);
      try (var rows = statement.executeQuery()) {
        if (rows.next()) {
          sql = rows.getString(1);
        }
      }
    }
    if (sql == null || !FTS5.matcher(sql).find()) {
      return;
    }
    for (Property property : entityType.getProperties()) {
      var column = ((ColumnMetadata) property.getData().get("COLUMN")).getName();
      var unindexed =
          Pattern.compile("(?i)\\b" + Pattern.quote(column) + "\\s+unindexed\\b").matcher(sql);
      if (!unindexed.find()) {
        property.getData().put(MetaDataSerializer.PATH_TYPE, FULL_TEXT_STRING_PATH);
      }
    }
    addField(entityType, Fts5Table.class, fieldName(entityType, "fts5"), "this");
  }

  private static void useFullTextPath(Property property) {
    if (String.class.getName().equals(property.getType().getFullName())) {
      property.getData().put(MetaDataSerializer.PATH_TYPE, FULL_TEXT_STRING_PATH);
    }
  }

  private static void addField(
      EntityType entityType, Class<?> type, String name, String arguments) {
    AdditionalField.of(entityType)
        .add(
            new AdditionalField(
                new ClassType(type), name, "new " + type.getSimpleName() + "(" + arguments + ")"));
  }

  private static String propertyNames(EntityType entityType, List<String> columns) {
    return columns.stream()
        .map(
            column ->
                property(entityType, column)
                    .map(Property::getEscapedName)
                    .orElseThrow(
                        () ->
                            new IllegalStateException(
                                "No property for full-text column " + column)))
        .collect(Collectors.joining(", "));
  }

  private static Optional<Property> property(EntityType entityType, String column) {
    return entityType.getProperties().stream()
        .filter(
            property ->
                ((ColumnMetadata) property.getData().get("COLUMN"))
                    .getName()
                    .equalsIgnoreCase(column))
        .findFirst();
  }

  private static String fieldName(EntityType entityType, String indexName) {
    var name = new StringBuilder();
    for (var part : indexName.split("[^A-Za-z0-9]+")) {
      if (!part.isEmpty()) {
        name.append(
            name.isEmpty()
                ? part.toLowerCase(Locale.ROOT)
                : Character.toUpperCase(part.charAt(0))
                    + part.substring(1).toLowerCase(Locale.ROOT));
      }
    }
    var candidate = name.toString();
    var taken =
        entityType.getProperties().stream()
                .anyMatch(property -> property.getEscapedName().equals(candidate))
            || AdditionalField.of(entityType).stream()
                .anyMatch(field -> field.name().equals(candidate));
    return taken ? candidate + "Index" : candidate;
  }

  private static String bracketQuoted(String identifier) {
    return "[" + identifier.replace("]", "]]") + "]";
  }
}
