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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLExpressions;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@code SQLServerFullText} creates SQL Server full-text predicates and table-valued functions. Use
 * it with {@link SQLServerFullTextTemplates}. The columns must belong to a full-text index.
 */
public final class SQLServerFullText {

  private SQLServerFullText() {}

  public static BooleanExpression contains(Path<?> column, String searchCondition) {
    return contains(List.of(column), searchCondition);
  }

  public static BooleanExpression contains(
      List<? extends Path<?>> columns, String searchCondition) {
    return Expressions.booleanOperation(
        FullTextOps.CONTAINS, FullTextColumns.of(columns), new BoundText(searchCondition));
  }

  public static BooleanExpression freetext(Path<?> column, String freetext) {
    return freetext(List.of(column), freetext);
  }

  public static BooleanExpression freetext(List<? extends Path<?>> columns, String freetext) {
    return Expressions.booleanOperation(
        FullTextOps.FREETEXT, FullTextColumns.of(columns), new BoundText(freetext));
  }

  /**
   * {@code CONTAINSTABLE}, to join on {@link FullTextTable#key} and to rank by {@link
   * FullTextTable#rank}
   */
  public static FullTextTable containsTable(
      RelationalPath<?> table,
      List<? extends Path<?>> columns,
      String searchCondition,
      String alias) {
    return fullTextTable("containstable", table, columns, searchCondition, alias);
  }

  public static FullTextTable freetextTable(
      RelationalPath<?> table, List<? extends Path<?>> columns, String freetext, String alias) {
    return fullTextTable("freetexttable", table, columns, freetext, alias);
  }

  private static FullTextTable fullTextTable(
      String function,
      RelationalPath<?> table,
      List<? extends Path<?>> columns,
      String text,
      String alias) {
    var arguments =
        Expressions.simpleOperation(
            Object.class,
            FullTextOps.FULLTEXT_TABLE_ARGUMENTS,
            tableName(table),
            columnNames(columns),
            new BoundText(text));
    return new FullTextTable(
        SQLExpressions.relationalFunctionCall(Object.class, function, arguments), alias);
  }

  private static Expression<Object> tableName(RelationalPath<?> table) {
    var name = bracketQuoted(table.getTableName());
    if (table.getSchemaName() != null && !table.getSchemaName().isEmpty()) {
      name = bracketQuoted(table.getSchemaName()) + "." + name;
    }
    return Expressions.template(Object.class, name);
  }

  private static Expression<Object> columnNames(List<? extends Path<?>> columns) {
    var names =
        FullTextColumns.requireNonEmpty(columns).stream()
            .map(column -> bracketQuoted(ColumnMetadata.getName(column)))
            .collect(Collectors.joining(", "));
    return Expressions.template(Object.class, names);
  }

  private static String bracketQuoted(String identifier) {
    return "[" + identifier.replace("]", "]]") + "]";
  }
}
