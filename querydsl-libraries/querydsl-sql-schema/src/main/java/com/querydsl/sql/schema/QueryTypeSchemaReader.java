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

import com.querydsl.core.types.Path;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.RelationalPath;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * This builds a {@link ResolvedSchema}. It uses {@link Table} declarations and classic Q-classes.
 * Classic Q-classes only carry column types, nullability, and the primary key. So their indexes,
 * default values, and foreign keys are not part of the model.
 */
public final class QueryTypeSchemaReader {

  private QueryTypeSchemaReader() {}

  public static ResolvedSchema read(RelationalPath<?>... tables) {
    return read(List.of(tables));
  }

  public static ResolvedSchema read(Collection<? extends RelationalPath<?>> tables) {
    List<ResolvedTable> resolvedTables = new ArrayList<>(tables.size());
    for (RelationalPath<?> table : tables) {
      resolvedTables.add(
          table instanceof Table<?> declared
              ? readDeclaredTable(declared)
              : readClassicQClass(table));
    }
    return new ResolvedSchema(resolvedTables);
  }

  private static ResolvedTable readDeclaredTable(Table<?> table) {
    var declaration = table.getDeclaration();
    List<ResolvedForeignKey> foreignKeys = new ArrayList<>();
    for (DeclaredForeignKey foreignKey : declaration.getForeignKeys()) {
      foreignKeys.add(resolveForeignKey(table, foreignKey));
    }
    return new ResolvedTable(
        table.getSchemaAndTable(),
        readColumns(table, declaration.getColumns()),
        readPrimaryKey(table, declaration.getPrimaryKeyName()),
        foreignKeys,
        declaration.getIndexes(),
        declaration.getChecks());
  }

  private static ResolvedTable readClassicQClass(RelationalPath<?> table) {
    return new ResolvedTable(
        table.getSchemaAndTable(),
        readColumns(table, Map.of()),
        readPrimaryKey(table, null),
        List.of(),
        List.of(),
        List.of());
  }

  private static List<ResolvedColumn> readColumns(
      RelationalPath<?> table, Map<String, DeclaredColumn> declaredColumns) {
    var primaryKey = table.getPrimaryKey();
    List<? extends Path<?>> keyColumns =
        primaryKey != null ? primaryKey.getLocalColumns() : List.of();
    List<ResolvedColumn> columns = new ArrayList<>();
    for (Path<?> column : table.getColumns()) {
      var metadata = table.getMetadata(column);
      if (metadata == null || !metadata.hasJdbcType()) {
        throw new IllegalArgumentException(
            "Column " + column + " of " + table.getTableName() + " has no JDBC type");
      }
      var declaration = declaredColumns.get(metadata.getName());
      if (declaration == null) {
        declaration = DeclaredColumn.of(portableColumnType(table, column, metadata));
      }
      var notNull = !metadata.isNullable() || keyColumns.contains(column);
      columns.add(new ResolvedColumn(metadata.getName(), notNull, declaration));
    }
    return columns;
  }

  private static ColumnType<?> portableColumnType(
      RelationalPath<?> table, Path<?> column, ColumnMetadata metadata) {
    var portableType = PortableSqlType.forJdbcType(metadata.getJdbcType());
    if (portableType == null) {
      throw new IllegalArgumentException(
          "Column "
              + metadata.getName()
              + " of "
              + table.getTableName()
              + " has JDBC type "
              + metadata.getJdbcType()
              + " without a portable DDL type; declare the table with Table");
    }
    return new StandardColumnType<>(
        portableType,
        column.getType(),
        metadata.getJdbcType(),
        metadata.hasSize() ? metadata.getSize() : 0,
        metadata.hasDigits() ? metadata.getDigits() : 0);
  }

  @Nullable
  private static ResolvedPrimaryKey readPrimaryKey(
      RelationalPath<?> table, @Nullable String primaryKeyName) {
    var primaryKey = table.getPrimaryKey();
    if (primaryKey == null) {
      return null;
    }
    List<String> columnNames = new ArrayList<>();
    for (Path<?> column : primaryKey.getLocalColumns()) {
      columnNames.add(getColumnName(table, column));
    }
    return new ResolvedPrimaryKey(primaryKeyName, columnNames);
  }

  private static ResolvedForeignKey resolveForeignKey(
      Table<?> source, DeclaredForeignKey foreignKey) {
    RelationalPath<?> target =
        foreignKey.targetTableClass() == source.getClass() ? source : instance(foreignKey);
    List<String> targetColumnNames = new ArrayList<>();
    for (String propertyName : foreignKey.targetPropertyNames()) {
      targetColumnNames.add(resolveTargetColumnName(foreignKey, target, propertyName));
    }
    return new ResolvedForeignKey(
        foreignKey.name(),
        foreignKey.columnNames(),
        target.getSchemaAndTable(),
        targetColumnNames,
        foreignKey.onDelete(),
        foreignKey.onUpdate());
  }

  private static String resolveTargetColumnName(
      DeclaredForeignKey foreignKey, RelationalPath<?> target, String propertyName) {
    for (Path<?> column : target.getColumns()) {
      if (column.getMetadata().getName().equals(propertyName)) {
        return getColumnName(target, column);
      }
    }
    throw new IllegalArgumentException(
        "Foreign key "
            + foreignKey.name()
            + " references unknown property "
            + propertyName
            + " of "
            + foreignKey.targetTableClass().getName());
  }

  private static String getColumnName(RelationalPath<?> table, Path<?> column) {
    var metadata = table.getMetadata(column);
    return metadata != null ? metadata.getName() : ColumnMetadata.getName(column);
  }

  private static RelationalPath<?> instance(DeclaredForeignKey foreignKey) {
    try {
      return instance(foreignKey.targetTableClass());
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "Foreign key " + foreignKey.name() + ": " + e.getMessage(), e);
    }
  }

  /**
   * The public static instance of a table class, or a new one from its public {@code (String)}
   * constructor.
   */
  public static RelationalPath<?> instance(Class<?> tableClass) {
    if (!RelationalPath.class.isAssignableFrom(tableClass)) {
      throw new IllegalArgumentException(tableClass.getName() + " is not a RelationalPath");
    }
    for (var field : tableClass.getFields()) {
      if (Modifier.isStatic(field.getModifiers()) && tableClass.isAssignableFrom(field.getType())) {
        try {
          var staticInstance = field.get(null);
          if (staticInstance != null) {
            return (RelationalPath<?>) staticInstance;
          }
        } catch (IllegalAccessException e) {
          throw new IllegalArgumentException(e);
        }
      }
    }
    try {
      var simpleName = tableClass.getSimpleName();
      return (RelationalPath<?>)
          tableClass
              .getConstructor(String.class)
              .newInstance(Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1));
    } catch (NoSuchMethodException
        | InstantiationException
        | IllegalAccessException
        | InvocationTargetException e) {
      throw new IllegalArgumentException(
          tableClass.getName()
              + " has neither a public static instance nor a public (String) constructor",
          e);
    }
  }
}
