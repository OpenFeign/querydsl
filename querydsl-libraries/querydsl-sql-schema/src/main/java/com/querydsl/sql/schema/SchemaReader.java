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
 * Builds a {@link SchemaModel} from {@link Table} declarations and from classic Q-classes. Classic
 * Q-classes only carry column types, nullability and the primary key, so their indexes, defaults
 * and foreign keys are not part of the model.
 */
public final class SchemaReader {

  private SchemaReader() {}

  public static SchemaModel read(RelationalPath<?>... tables) {
    return read(List.of(tables));
  }

  public static SchemaModel read(Collection<? extends RelationalPath<?>> tables) {
    List<TableModel> models = new ArrayList<>(tables.size());
    for (RelationalPath<?> table : tables) {
      models.add(table instanceof Table<?> declared ? readTable(declared) : readClassic(table));
    }
    return new SchemaModel(models);
  }

  private static TableModel readTable(Table<?> table) {
    var definition = table.getDefinition();
    List<ForeignKeyModel> foreignKeys = new ArrayList<>();
    for (ForeignKeyDefinition foreignKey : definition.getForeignKeys()) {
      foreignKeys.add(resolve(table, foreignKey));
    }
    return new TableModel(
        table.getSchemaAndTable(),
        definition.getColumns(),
        primaryKey(table, definition.getPrimaryKeyName()),
        foreignKeys,
        definition.getIndexes(),
        definition.getChecks());
  }

  private static TableModel readClassic(RelationalPath<?> table) {
    List<ColumnDefinition> columns = new ArrayList<>();
    for (Path<?> column : table.getColumns()) {
      var metadata = table.getMetadata(column);
      if (metadata == null || !metadata.hasJdbcType()) {
        throw new IllegalArgumentException(
            "Column " + column + " of " + table.getTableName() + " has no JDBC type");
      }
      var type = StandardType.forJdbcType(metadata.getJdbcType());
      if (type == null) {
        throw new IllegalArgumentException(
            "Column "
                + metadata.getName()
                + " of "
                + table.getTableName()
                + " has JDBC type "
                + metadata.getJdbcType()
                + " without a portable DDL type; declare the table with Table");
      }
      var columnType =
          new StandardColumnType<>(
              type,
              column.getType(),
              metadata.getJdbcType(),
              metadata.hasSize() ? metadata.getSize() : 0,
              metadata.hasDigits() ? metadata.getDigits() : 0);
      columns.add(
          new ColumnDefinition(
              metadata.getName(),
              column.getMetadata().getName(),
              columnType,
              !metadata.isNullable(),
              false,
              false,
              null,
              Map.of()));
    }
    return new TableModel(
        table.getSchemaAndTable(),
        columns,
        primaryKey(table, null),
        List.of(),
        List.of(),
        List.of());
  }

  @Nullable
  private static PrimaryKeyModel primaryKey(RelationalPath<?> table, @Nullable String name) {
    var primaryKey = table.getPrimaryKey();
    if (primaryKey == null) {
      return null;
    }
    List<String> columns = new ArrayList<>();
    for (Path<?> column : primaryKey.getLocalColumns()) {
      columns.add(columnName(table, column));
    }
    return new PrimaryKeyModel(name, columns);
  }

  private static ForeignKeyModel resolve(Table<?> source, ForeignKeyDefinition foreignKey) {
    RelationalPath<?> target =
        foreignKey.getTarget() == source.getClass() ? source : instance(foreignKey);
    List<String> targetColumns = new ArrayList<>();
    for (String property : foreignKey.getTargetProperties()) {
      targetColumns.add(targetColumn(foreignKey, target, property));
    }
    return new ForeignKeyModel(
        foreignKey.getName(),
        foreignKey.getColumns(),
        target.getSchemaAndTable(),
        targetColumns,
        foreignKey.getOnDelete(),
        foreignKey.getOnUpdate());
  }

  private static String targetColumn(
      ForeignKeyDefinition foreignKey, RelationalPath<?> target, String property) {
    for (Path<?> column : target.getColumns()) {
      if (column.getMetadata().getName().equals(property)) {
        return columnName(target, column);
      }
    }
    for (Path<?> column : target.getColumns()) {
      if (columnName(target, column).equals(property)) {
        return property;
      }
    }
    throw new IllegalArgumentException(
        "Foreign key "
            + foreignKey.getName()
            + " references unknown property "
            + property
            + " of "
            + foreignKey.getTarget().getName());
  }

  private static String columnName(RelationalPath<?> table, Path<?> column) {
    var metadata = table.getMetadata(column);
    return metadata != null ? metadata.getName() : ColumnMetadata.getName(column);
  }

  private static RelationalPath<?> instance(ForeignKeyDefinition foreignKey) {
    try {
      return instance(foreignKey.getTarget());
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException(
          "Foreign key " + foreignKey.getName() + ": " + e.getMessage(), e);
    }
  }

  /**
   * The public static instance of a table class, or a new one from its public {@code (String)}
   * constructor.
   */
  public static RelationalPath<?> instance(Class<?> type) {
    if (!RelationalPath.class.isAssignableFrom(type)) {
      throw new IllegalArgumentException(type.getName() + " is not a RelationalPath");
    }
    for (var field : type.getFields()) {
      if (Modifier.isStatic(field.getModifiers()) && type.isAssignableFrom(field.getType())) {
        try {
          var value = field.get(null);
          if (value != null) {
            return (RelationalPath<?>) value;
          }
        } catch (IllegalAccessException e) {
          throw new IllegalArgumentException(e);
        }
      }
    }
    try {
      var name = type.getSimpleName();
      return (RelationalPath<?>)
          type.getConstructor(String.class)
              .newInstance(Character.toLowerCase(name.charAt(0)) + name.substring(1));
    } catch (NoSuchMethodException
        | InstantiationException
        | IllegalAccessException
        | InvocationTargetException e) {
      throw new IllegalArgumentException(
          type.getName()
              + " has neither a public static instance nor a public (String) constructor",
          e);
    }
  }
}
