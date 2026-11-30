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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.sql.RelationalPath;

/**
 * {@code SQLiteFullText} creates searches over SQLite FTS5 virtual tables. Use it with {@link
 * SQLiteFullTextTemplates}.
 */
public final class SQLiteFullText {

  private SQLiteFullText() {}

  /** Searches every column of the FTS5 table */
  public static BooleanExpression match(RelationalPath<?> table, String query) {
    return Expressions.booleanOperation(
        FullTextOps.FTS5_MATCH, hiddenColumn(table), new BoundText(query));
  }

  public static BooleanExpression match(Path<String> column, String query) {
    return Expressions.booleanOperation(FullTextOps.FTS5_MATCH, column, new BoundText(query));
  }

  /** The BM25 score of the current match. Lower is better, so sort in ascending order. */
  public static NumberExpression<Double> bm25(RelationalPath<?> table) {
    return Expressions.numberOperation(Double.class, FullTextOps.FTS5_BM25, hiddenColumn(table));
  }

  /**
   * @param columnIndex the zero based position of the column in the FTS5 table
   */
  public static StringExpression highlight(
      RelationalPath<?> table, int columnIndex, String openMarker, String closeMarker) {
    return Expressions.stringOperation(
        FullTextOps.FTS5_HIGHLIGHT,
        hiddenColumn(table),
        ConstantImpl.create(columnIndex),
        new BoundText(openMarker),
        new BoundText(closeMarker));
  }

  /**
   * @param columnIndex the zero based position of the column in the FTS5 table, or {@code -1} to
   *     pick the best column
   * @param maxTokens the maximum number of tokens in the snippet, at most 64
   */
  public static StringExpression snippet(
      RelationalPath<?> table,
      int columnIndex,
      String openMarker,
      String closeMarker,
      String ellipsis,
      int maxTokens) {
    return Expressions.stringOperation(
        FullTextOps.FTS5_SNIPPET,
        hiddenColumn(table),
        ConstantImpl.create(columnIndex),
        new BoundText(openMarker),
        new BoundText(closeMarker),
        new BoundText(ellipsis),
        ConstantImpl.create(maxTokens));
  }

  private static Expression<Object> hiddenColumn(RelationalPath<?> table) {
    return Expressions.path(Object.class, table, table.getTableName());
  }
}
