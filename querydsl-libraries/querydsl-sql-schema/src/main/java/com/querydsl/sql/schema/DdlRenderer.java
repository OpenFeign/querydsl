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
    for (TableModel table : schema.getTables()) {
      statements.add(createTable(table));
    }
    for (TableModel table : schema.getTables()) {
      for (IndexDefinition index : table.getIndexes()) {
        statements.add(createIndex(table, index));
      }
    }
    for (TableModel table : schema.getTables()) {
      for (ForeignKeyModel foreignKey : table.getForeignKeys()) {
        statements.add(addForeignKey(table, foreignKey));
      }
    }
    return statements;
  }

  List<String> drop(SchemaModel schema) {
    var tables = schema.getTables();
    List<String> statements = new ArrayList<>(tables.size());
    for (var i = tables.size() - 1; i >= 0; i--) {
      statements.add(dialect.dropTable(table(tables.get(i).getSchemaAndTable())));
    }
    return statements;
  }

  private String createTable(TableModel table) {
    List<String> lines = new ArrayList<>();
    var primaryKey = table.getPrimaryKey();
    for (ColumnDefinition column : table.getColumns()) {
      var inPrimaryKey = primaryKey != null && primaryKey.getColumns().contains(column.getName());
      lines.add(column(table, column, inPrimaryKey));
    }
    if (primaryKey != null) {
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
    return "create table "
        + table(table.getSchemaAndTable())
        + " (\n  "
        + String.join(",\n  ", lines)
        + "\n)";
  }

  private String column(TableModel table, ColumnDefinition column, boolean inPrimaryKey) {
    var type = column.ddlType(dialect);
    var line = new StringBuilder(column(table.getSchemaAndTable(), column.getName())).append(' ');
    line.append(column.isIdentity() ? dialect.identityColumn(type) : type);
    var defaultValue = column.getDefaultValue();
    if (defaultValue != null) {
      line.append(" default ").append(defaultValue(defaultValue));
    }
    if (column.isNotNull() || inPrimaryKey) {
      line.append(" not null");
    }
    if (column.isUnique()) {
      line.append(" unique");
    }
    return line.toString();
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
            .append(constraint(foreignKey.getName()))
            .append("foreign key (")
            .append(columns(table.getSchemaAndTable(), foreignKey.getColumns()))
            .append(") references ")
            .append(table(foreignKey.getTarget()))
            .append(" (")
            .append(columns(foreignKey.getTarget(), foreignKey.getTargetColumns()))
            .append(')');
    if (foreignKey.getOnDelete() != null) {
      sql.append(" on delete ").append(dialect.foreignKeyAction(foreignKey.getOnDelete()));
    }
    if (foreignKey.getOnUpdate() != null) {
      sql.append(" on update ").append(dialect.foreignKeyAction(foreignKey.getOnUpdate()));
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
