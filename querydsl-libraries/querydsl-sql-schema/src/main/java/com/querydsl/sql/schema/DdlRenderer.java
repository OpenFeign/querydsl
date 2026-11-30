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

import com.querydsl.core.types.Expression;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SchemaAndTable;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

final class DdlRenderer {

  private final DdlDialect dialect;

  private final Configuration configuration;

  private final SQLTemplates templates;

  DdlRenderer(DdlDialect dialect, Configuration configuration) {
    this.dialect = dialect;
    this.configuration = configuration;
    this.templates = configuration.getTemplates();
  }

  List<String> create(SchemaModel schema) {
    List<String> statements = new ArrayList<>();
    var tables = ordered(schema);
    for (TableModel table : tables) {
      for (String sequence : sequences(table)) {
        statements.add("create sequence " + sequence);
      }
      statements.add(createTable(table));
    }
    for (TableModel table : tables) {
      for (ColumnDefinition column : table.getColumns()) {
        if (indexedUnique(column)) {
          statements.add(
              "create unique index "
                  + templates.quoteIdentifier(
                      table.getSchemaAndTable().getTable() + "_" + column.getName() + "_key")
                  + " on "
                  + table(table.getSchemaAndTable())
                  + " ("
                  + column(table.getSchemaAndTable(), column.getName())
                  + ") "
                  + dialect.nullableUniqueIndexOptions());
        }
      }
      for (IndexDefinition index : table.getIndexes()) {
        statements.add(createIndex(table, index));
      }
    }
    if (!dialect.inlineForeignKeys()) {
      for (TableModel table : tables) {
        for (ForeignKeyModel foreignKey : table.getForeignKeys()) {
          statements.add(addForeignKey(table, foreignKey));
        }
      }
    }
    return statements;
  }

  List<String> drop(SchemaModel schema) {
    var tables = ordered(schema);
    List<String> statements = new ArrayList<>(tables.size());
    for (var i = tables.size() - 1; i >= 0; i--) {
      statements.add(dialect.dropTable(table(tables.get(i).getSchemaAndTable())));
      for (String sequence : sequences(tables.get(i))) {
        statements.add("drop sequence if exists " + sequence);
      }
    }
    return statements;
  }

  private List<TableModel> ordered(SchemaModel schema) {
    var tables = schema.getTables();
    if (!dialect.inlineForeignKeys()) {
      return tables;
    }
    List<TableModel> ordered = new ArrayList<>(tables.size());
    List<TableModel> pending = new ArrayList<>(tables);
    while (!pending.isEmpty()) {
      var ready =
          pending.stream()
              .filter(
                  table ->
                      table.getForeignKeys().stream()
                          .map(ForeignKeyModel::getTarget)
                          .filter(target -> !target.equals(table.getSchemaAndTable()))
                          .allMatch(
                              target ->
                                  schema.getTable(target) == null
                                      || ordered.contains(schema.getTable(target))))
              .findFirst()
              .orElse(pending.get(0));
      ordered.add(ready);
      pending.remove(ready);
    }
    return ordered;
  }

  private List<String> sequences(TableModel table) {
    if (!dialect.identityBySequence()) {
      return List.of();
    }
    return table.getColumns().stream()
        .filter(ColumnDefinition::isIdentity)
        .map(column -> sequence(table, column))
        .toList();
  }

  private static String sequence(TableModel table, ColumnDefinition column) {
    return table.getSchemaAndTable().getTable() + "_" + column.getName() + "_seq";
  }

  private String createTable(TableModel table) {
    if (!table.getForeignKeys().isEmpty() && !dialect.supportsForeignKeys()) {
      throw new UnsupportedDdlException(
          dialect, "foreign key " + table.getForeignKeys().get(0).getName());
    }
    if (!table.getChecks().isEmpty() && !dialect.supportsCheckConstraints()) {
      throw new UnsupportedDdlException(
          dialect, "check constraint " + table.getChecks().get(0).getName());
    }
    List<String> lines = new ArrayList<>();
    var primaryKey = table.getPrimaryKey();
    var identityKey = false;
    for (ColumnDefinition column : table.getColumns()) {
      var inPrimaryKey = primaryKey != null && primaryKey.getColumns().contains(column.getName());
      identityKey |= inPrimaryKey && column.isIdentity() && primaryKey.getColumns().size() == 1;
      lines.add(column(table, column, inPrimaryKey));
    }
    if (primaryKey != null && !(identityKey && dialect.identityIsPrimaryKey())) {
      lines.add(
          constraint(primaryKey.getName())
              + "primary key ("
              + columns(table.getSchemaAndTable(), primaryKey.getColumns())
              + ")");
    }
    for (CheckDefinition check : table.getChecks()) {
      var condition = check.getSql() != null ? check.getSql() : expression(check.getCondition());
      lines.add(constraint(check.getName()) + "check (" + condition + ")");
    }
    if (dialect.inlineForeignKeys()) {
      for (ForeignKeyModel foreignKey : table.getForeignKeys()) {
        lines.add(foreignKey(table, foreignKey));
      }
    }
    return "create table "
        + table(table.getSchemaAndTable())
        + " (\n  "
        + String.join(",\n  ", lines)
        + "\n)";
  }

  private String column(TableModel table, ColumnDefinition column, boolean inPrimaryKey) {
    var type = column.ddlType(dialect);
    var line = new StringBuilder(column(table.getSchemaAndTable(), column.getName())).append(' ');
    if (!column.isIdentity()) {
      line.append(type);
    } else if (dialect.identityBySequence()) {
      line.append(type).append(" default nextval('").append(sequence(table, column)).append("')");
    } else {
      line.append(dialect.identityColumn(type));
    }
    var defaultValue = column.getDefaultValue();
    if (defaultValue != null) {
      line.append(" default ").append(defaultValue(defaultValue));
    }
    if (column.isNotNull() || inPrimaryKey) {
      line.append(" not null");
    }
    if (column.isUnique() && !indexedUnique(column)) {
      line.append(" unique");
    }
    return line.toString();
  }

  private boolean indexedUnique(ColumnDefinition column) {
    return column.isUnique() && !column.isNotNull() && dialect.nullableUniqueIndexOptions() != null;
  }

  private String defaultValue(DefaultValue defaultValue) {
    return switch (defaultValue.getKind()) {
      case LITERAL -> configuration.asLiteral(defaultValue.getValue());
      case EXPRESSION ->
          dialect.defaultExpression(expression((Expression<?>) defaultValue.getValue()));
      case SQL -> (String) defaultValue.getValue();
    };
  }

  private String createIndex(TableModel table, IndexDefinition index) {
    var method = index.getMethod();
    var sql = new StringBuilder("create ").append(index.isUnique() ? "unique " : "");
    if (method != null && !method.kind(dialect).isEmpty()) {
      sql.append(method.kind(dialect)).append(' ');
    }
    sql.append("index ")
        .append(templates.quoteIdentifier(index.getName()))
        .append(" on ")
        .append(table(table.getSchemaAndTable()));
    if (method != null && !method.using(dialect).isEmpty()) {
      sql.append(" using ").append(method.using(dialect));
    }
    var operatorClass = method != null ? method.operatorClass(dialect) : "";
    sql.append(" (")
        .append(
            index.getColumns().stream()
                .map(column -> column(table.getSchemaAndTable(), column))
                .map(column -> operatorClass.isEmpty() ? column : column + " " + operatorClass)
                .collect(Collectors.joining(", ")))
        .append(')');
    if (method != null && !method.options(dialect).isEmpty()) {
      sql.append(' ').append(method.options(dialect));
    }
    if (index.getWhere() != null) {
      if (!dialect.supportsPartialIndexes()) {
        throw new UnsupportedDdlException(dialect, "partial index " + index.getName());
      }
      sql.append(" where ").append(expression(index.getWhere()));
    }
    return sql.toString();
  }

  private String addForeignKey(TableModel table, ForeignKeyModel foreignKey) {
    var sql =
        new StringBuilder("alter table ")
            .append(table(table.getSchemaAndTable()))
            .append(" add ")
            .append(foreignKey(table, foreignKey));
    return sql.toString();
  }

  private String foreignKey(TableModel table, ForeignKeyModel foreignKey) {
    var sql =
        new StringBuilder(constraint(foreignKey.getName()))
            .append("foreign key (")
            .append(columns(table.getSchemaAndTable(), foreignKey.getColumns()))
            .append(") references ")
            .append(table(foreignKey.getTarget()))
            .append(" (")
            .append(columns(foreignKey.getTarget(), foreignKey.getTargetColumns()))
            .append(')');
    var onDelete =
        foreignKey.getOnDelete() != null ? dialect.foreignKeyAction(foreignKey.getOnDelete()) : "";
    if (!onDelete.isEmpty()) {
      sql.append(" on delete ").append(onDelete);
    }
    var onUpdate =
        foreignKey.getOnUpdate() != null ? dialect.onUpdateAction(foreignKey.getOnUpdate()) : "";
    if (!onUpdate.isEmpty()) {
      sql.append(" on update ").append(onUpdate);
    }
    return sql.toString();
  }

  private String constraint(@Nullable String name) {
    return name != null ? "constraint " + templates.quoteIdentifier(name) + " " : "";
  }

  private String expression(Expression<?> expression) {
    return DdlExpressionSerializer.render(configuration, expression);
  }

  private String table(SchemaAndTable schemaAndTable) {
    var target = configuration.getOverride(schemaAndTable);
    var table = templates.quoteIdentifier(target.getTable());
    if (templates.isPrintSchema() && target.getSchema() != null) {
      return templates.quoteIdentifier(target.getSchema()) + "." + table;
    }
    return table;
  }

  private String column(SchemaAndTable schemaAndTable, String column) {
    return templates.quoteIdentifier(configuration.getColumnOverride(schemaAndTable, column));
  }

  private String columns(SchemaAndTable schemaAndTable, List<String> columns) {
    return columns.stream()
        .map(column -> column(schemaAndTable, column))
        .collect(Collectors.joining(", "));
  }
}
