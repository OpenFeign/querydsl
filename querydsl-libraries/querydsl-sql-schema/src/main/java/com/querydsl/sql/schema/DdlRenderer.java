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

  List<String> renderCreateStatements(ResolvedSchema schema) {
    List<String> statements = new ArrayList<>();
    for (ResolvedTable table : schema.getTables()) {
      statements.add(createTableSql(table));
    }
    for (ResolvedTable table : schema.getTables()) {
      for (DeclaredIndex index : table.indexes()) {
        statements.add(createIndexSql(table, index));
      }
    }
    for (ResolvedTable table : schema.getTables()) {
      for (ResolvedForeignKey foreignKey : table.foreignKeys()) {
        statements.add(addForeignKeySql(table, foreignKey));
      }
    }
    return statements;
  }

  List<String> renderDropStatements(ResolvedSchema schema) {
    var tables = schema.getTables();
    List<String> statements = new ArrayList<>(tables.size());
    for (var i = tables.size() - 1; i >= 0; i--) {
      statements.add(dialect.renderDropTable(qualifiedTableName(tables.get(i).schemaAndTable())));
    }
    return statements;
  }

  private String createTableSql(ResolvedTable table) {
    List<String> lines = new ArrayList<>();
    for (ResolvedColumn column : table.columns()) {
      lines.add(columnDefinitionSql(table, column));
    }
    var primaryKey = table.primaryKey();
    if (primaryKey != null) {
      lines.add(
          constraintPrefix(primaryKey.name())
              + "primary key ("
              + quotedColumnList(table.schemaAndTable(), primaryKey.columnNames())
              + ")");
    }
    for (DeclaredCheck check : table.checks()) {
      lines.add(
          constraintPrefix(check.name()) + "check (" + check.renderCondition(configuration) + ")");
    }
    return "create table "
        + qualifiedTableName(table.schemaAndTable())
        + " (\n  "
        + String.join(",\n  ", lines)
        + "\n)";
  }

  private String columnDefinitionSql(ResolvedTable table, ResolvedColumn column) {
    var declaration = column.declaration();
    var ddlType = declaration.getDdlType(dialect);
    var line =
        new StringBuilder(quotedColumnName(table.schemaAndTable(), column.name())).append(' ');
    line.append(declaration.identity() ? dialect.appendIdentityClause(ddlType) : ddlType);
    var defaultValue = declaration.defaultValue();
    if (defaultValue != null) {
      line.append(" default ").append(defaultValue.render(dialect, configuration));
    }
    if (column.notNull()) {
      line.append(" not null");
    }
    if (declaration.unique()) {
      line.append(" unique");
    }
    return line.toString();
  }

  private String createIndexSql(ResolvedTable table, DeclaredIndex index) {
    var method = index.method();
    var sql = new StringBuilder("create ").append(index.unique() ? "unique " : "");
    if (method != null && !method.renderIndexKind(dialect).isEmpty()) {
      sql.append(method.renderIndexKind(dialect)).append(' ');
    }
    sql.append("index ")
        .append(templates.quoteIdentifier(index.name()))
        .append(" on ")
        .append(qualifiedTableName(table.schemaAndTable()));
    if (method != null && !method.renderAccessMethod(dialect).isEmpty()) {
      sql.append(" using ").append(method.renderAccessMethod(dialect));
    }
    var operatorClass = method != null ? method.renderOperatorClass(dialect) : "";
    sql.append(" (")
        .append(
            index.columnNames().stream()
                .map(column -> quotedColumnName(table.schemaAndTable(), column))
                .map(column -> operatorClass.isEmpty() ? column : column + " " + operatorClass)
                .collect(Collectors.joining(", ")))
        .append(')');
    if (method != null && !method.renderOptions(dialect).isEmpty()) {
      sql.append(' ').append(method.renderOptions(dialect));
    }
    if (index.whereCondition() != null) {
      if (!dialect.supportsPartialIndexes()) {
        throw new UnsupportedDdlException(dialect, "partial index " + index.name());
      }
      sql.append(" where ").append(renderExpressionSql(index.whereCondition()));
    }
    return sql.toString();
  }

  private String addForeignKeySql(ResolvedTable table, ResolvedForeignKey foreignKey) {
    var sql =
        new StringBuilder("alter table ")
            .append(qualifiedTableName(table.schemaAndTable()))
            .append(" add ")
            .append(constraintPrefix(foreignKey.name()))
            .append("foreign key (")
            .append(quotedColumnList(table.schemaAndTable(), foreignKey.columnNames()))
            .append(") references ")
            .append(qualifiedTableName(foreignKey.targetTable()))
            .append(" (")
            .append(quotedColumnList(foreignKey.targetTable(), foreignKey.targetColumnNames()))
            .append(')');
    if (foreignKey.onDelete() != null) {
      sql.append(" on delete ").append(dialect.renderForeignKeyAction(foreignKey.onDelete()));
    }
    if (foreignKey.onUpdate() != null) {
      sql.append(" on update ").append(dialect.renderForeignKeyAction(foreignKey.onUpdate()));
    }
    return sql.toString();
  }

  private String constraintPrefix(@Nullable String name) {
    return name != null ? "constraint " + templates.quoteIdentifier(name) + " " : "";
  }

  private String renderExpressionSql(Expression<?> expression) {
    return DdlExpressionSerializer.render(configuration, expression);
  }

  private String qualifiedTableName(SchemaAndTable schemaAndTable) {
    var overriddenTable = configuration.getOverride(schemaAndTable);
    var quotedTableName = templates.quoteIdentifier(overriddenTable.getTable());
    if (templates.isPrintSchema() && overriddenTable.getSchema() != null) {
      return templates.quoteIdentifier(overriddenTable.getSchema()) + "." + quotedTableName;
    }
    return quotedTableName;
  }

  private String quotedColumnName(SchemaAndTable schemaAndTable, String column) {
    return templates.quoteIdentifier(configuration.getColumnOverride(schemaAndTable, column));
  }

  private String quotedColumnList(SchemaAndTable schemaAndTable, List<String> columns) {
    return columns.stream()
        .map(column -> quotedColumnName(schemaAndTable, column))
        .collect(Collectors.joining(", "));
  }
}
