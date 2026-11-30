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
    var tables = orderTablesForCreation(schema);
    for (ResolvedTable table : tables) {
      for (String sequenceName : identitySequenceNames(table)) {
        statements.add("create sequence " + sequenceName);
      }
      statements.add(createTableSql(table));
    }
    for (ResolvedTable table : tables) {
      for (ResolvedColumn column : table.columns()) {
        if (rendersUniqueAsIndex(column)) {
          statements.add(
              "create unique index "
                  + templates.quoteIdentifier(
                      table.schemaAndTable().getTable() + "_" + column.name() + "_key")
                  + " on "
                  + qualifiedTableName(table.schemaAndTable())
                  + " ("
                  + quotedColumnName(table.schemaAndTable(), column.name())
                  + ") "
                  + dialect.renderNullableUniqueIndexOptions());
        }
      }
      for (DeclaredIndex index : table.indexes()) {
        statements.add(createIndexSql(table, index));
      }
    }
    if (!dialect.declaresForeignKeysInline()) {
      for (ResolvedTable table : tables) {
        for (ResolvedForeignKey foreignKey : table.foreignKeys()) {
          statements.add(addForeignKeySql(table, foreignKey));
        }
      }
    }
    return statements;
  }

  List<String> renderDropStatements(ResolvedSchema schema) {
    var tables = orderTablesForCreation(schema);
    List<String> statements = new ArrayList<>(tables.size());
    for (var i = tables.size() - 1; i >= 0; i--) {
      statements.add(dialect.renderDropTable(qualifiedTableName(tables.get(i).schemaAndTable())));
      for (String sequenceName : identitySequenceNames(tables.get(i))) {
        statements.add("drop sequence if exists " + sequenceName);
      }
    }
    return statements;
  }

  private List<ResolvedTable> orderTablesForCreation(ResolvedSchema schema) {
    var tables = schema.getTables();
    if (!dialect.declaresForeignKeysInline()) {
      return tables;
    }
    List<ResolvedTable> ordered = new ArrayList<>(tables.size());
    List<ResolvedTable> pending = new ArrayList<>(tables);
    while (!pending.isEmpty()) {
      var ready =
          pending.stream()
              .filter(
                  table ->
                      table.foreignKeys().stream()
                          .map(ResolvedForeignKey::targetTable)
                          .filter(target -> !target.equals(table.schemaAndTable()))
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

  private List<String> identitySequenceNames(ResolvedTable table) {
    if (!dialect.usesSequenceForIdentity()) {
      return List.of();
    }
    return table.columns().stream()
        .filter(column -> column.declaration().identity())
        .map(column -> identitySequenceName(table, column))
        .toList();
  }

  private static String identitySequenceName(ResolvedTable table, ResolvedColumn column) {
    return table.schemaAndTable().getTable() + "_" + column.name() + "_seq";
  }

  private String createTableSql(ResolvedTable table) {
    if (!table.foreignKeys().isEmpty() && !dialect.supportsForeignKeys()) {
      throw new UnsupportedDdlException(
          dialect, "foreign key " + table.foreignKeys().get(0).name());
    }
    if (!table.checks().isEmpty() && !dialect.supportsCheckConstraints()) {
      throw new UnsupportedDdlException(
          dialect, "check constraint " + table.checks().get(0).name());
    }
    List<String> lines = new ArrayList<>();
    var primaryKey = table.primaryKey();
    var identityPrimaryKey = false;
    for (ResolvedColumn column : table.columns()) {
      identityPrimaryKey |=
          primaryKey != null
              && primaryKey.columnNames().equals(List.of(column.name()))
              && column.declaration().identity();
      lines.add(columnDefinitionSql(table, column));
    }
    if (primaryKey != null && !(identityPrimaryKey && dialect.identityDeclaresPrimaryKey())) {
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
    if (dialect.declaresForeignKeysInline()) {
      for (ResolvedForeignKey foreignKey : table.foreignKeys()) {
        lines.add(foreignKeySql(table, foreignKey));
      }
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
    if (!declaration.identity()) {
      line.append(ddlType);
    } else if (dialect.usesSequenceForIdentity()) {
      line.append(ddlType)
          .append(" default nextval('")
          .append(identitySequenceName(table, column))
          .append("')");
    } else {
      line.append(dialect.appendIdentityClause(ddlType));
    }
    var defaultValue = declaration.defaultValue();
    if (defaultValue != null) {
      line.append(" default ").append(defaultValue.render(dialect, configuration));
    }
    if (column.notNull()) {
      line.append(" not null");
    }
    if (declaration.unique() && !rendersUniqueAsIndex(column)) {
      line.append(" unique");
    }
    return line.toString();
  }

  private boolean rendersUniqueAsIndex(ResolvedColumn column) {
    return column.declaration().unique()
        && !column.notNull()
        && dialect.renderNullableUniqueIndexOptions() != null;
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
    return "alter table "
        + qualifiedTableName(table.schemaAndTable())
        + " add "
        + foreignKeySql(table, foreignKey);
  }

  private String foreignKeySql(ResolvedTable table, ResolvedForeignKey foreignKey) {
    var sql =
        new StringBuilder(constraintPrefix(foreignKey.name()))
            .append("foreign key (")
            .append(quotedColumnList(table.schemaAndTable(), foreignKey.columnNames()))
            .append(") references ")
            .append(qualifiedTableName(foreignKey.targetTable()))
            .append(" (")
            .append(quotedColumnList(foreignKey.targetTable(), foreignKey.targetColumnNames()))
            .append(')');
    var onDeleteSql =
        foreignKey.onDelete() != null ? dialect.renderForeignKeyAction(foreignKey.onDelete()) : "";
    if (!onDeleteSql.isEmpty()) {
      sql.append(" on delete ").append(onDeleteSql);
    }
    var onUpdateSql =
        foreignKey.onUpdate() != null ? dialect.renderOnUpdateAction(foreignKey.onUpdate()) : "";
    if (!onUpdateSql.isEmpty()) {
      sql.append(" on update ").append(onUpdateSql);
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
