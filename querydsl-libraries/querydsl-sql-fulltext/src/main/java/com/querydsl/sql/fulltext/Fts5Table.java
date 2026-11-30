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
import java.io.Serial;
import java.io.Serializable;

/** The whole-table search and auxiliary functions of an SQLite FTS5 virtual table */
public class Fts5Table implements Serializable {

  @Serial private static final long serialVersionUID = -3530268171307617290L;

  private final RelationalPath<?> table;

  public Fts5Table(RelationalPath<?> table) {
    this.table = table;
  }

  public BooleanExpression match(String query) {
    return Expressions.booleanOperation(
        FullTextOps.FTS5_MATCH, hiddenColumn(), new BoundText(query));
  }

  /** The BM25 score of the current match. Lower is better, so sort in ascending order. */
  public NumberExpression<Double> bm25() {
    return Expressions.numberOperation(Double.class, FullTextOps.FTS5_BM25, hiddenColumn());
  }

  public StringExpression highlight(Path<String> column, String openMarker, String closeMarker) {
    return Expressions.stringOperation(
        FullTextOps.FTS5_HIGHLIGHT,
        hiddenColumn(),
        columnIndex(column),
        new BoundText(openMarker),
        new BoundText(closeMarker));
  }

  public StringExpression snippet(
      Path<String> column, String openMarker, String closeMarker, String ellipsis, int maxTokens) {
    return Expressions.stringOperation(
        FullTextOps.FTS5_SNIPPET,
        hiddenColumn(),
        columnIndex(column),
        new BoundText(openMarker),
        new BoundText(closeMarker),
        new BoundText(ellipsis),
        ConstantImpl.create(maxTokens));
  }

  private Expression<Integer> columnIndex(Path<String> column) {
    var index = table.getColumns().indexOf(column);
    if (index < 0) {
      throw new IllegalArgumentException(column + " is not a column of " + table);
    }
    return ConstantImpl.create(index);
  }

  private Expression<Object> hiddenColumn() {
    return Expressions.path(Object.class, table, table.getTableName());
  }
}
