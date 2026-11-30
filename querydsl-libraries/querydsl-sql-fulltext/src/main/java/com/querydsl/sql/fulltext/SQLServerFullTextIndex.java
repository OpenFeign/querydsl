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
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.stream.Collectors;

/** The SQL Server full-text index of a table, searching all of its indexed columns */
public class SQLServerFullTextIndex implements Serializable {

  @Serial private static final long serialVersionUID = 4709832170256348120L;

  private final RelationalPath<?> table;

  private final List<Path<?>> columns;

  public SQLServerFullTextIndex(RelationalPath<?> table, Path<?>... columns) {
    this.table = table;
    this.columns = FullTextColumns.requireNonEmpty(List.of(columns));
  }

  public BooleanExpression contains(String searchCondition) {
    return Expressions.booleanOperation(
        FullTextOps.CONTAINS, FullTextColumns.of(columns), new BoundText(searchCondition));
  }

  public BooleanExpression freetext(String freetext) {
    return Expressions.booleanOperation(
        FullTextOps.FREETEXT, FullTextColumns.of(columns), new BoundText(freetext));
  }

  public FullTextTable containsTable(String searchCondition, String alias) {
    return fullTextTable("containstable", searchCondition, alias);
  }

  public FullTextTable freetextTable(String freetext, String alias) {
    return fullTextTable("freetexttable", freetext, alias);
  }

  private FullTextTable fullTextTable(String function, String text, String alias) {
    var arguments =
        Expressions.simpleOperation(
            Object.class,
            FullTextOps.FULLTEXT_TABLE_ARGUMENTS,
            tableName(),
            columnNames(),
            new BoundText(text));
    return new FullTextTable(
        SQLExpressions.relationalFunctionCall(Object.class, function, arguments), alias);
  }

  private Expression<Object> tableName() {
    var name = bracketQuoted(table.getTableName());
    if (table.getSchemaName() != null && !table.getSchemaName().isEmpty()) {
      name = bracketQuoted(table.getSchemaName()) + "." + name;
    }
    return Expressions.template(Object.class, name);
  }

  private Expression<Object> columnNames() {
    var names =
        columns.stream()
            .map(column -> bracketQuoted(ColumnMetadata.getName(column)))
            .collect(Collectors.joining(", "));
    return Expressions.template(Object.class, names);
  }

  private static String bracketQuoted(String identifier) {
    return "[" + identifier.replace("]", "]]") + "]";
  }
}
