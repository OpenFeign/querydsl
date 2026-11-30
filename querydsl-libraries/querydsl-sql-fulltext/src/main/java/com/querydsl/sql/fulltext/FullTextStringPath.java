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
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringPath;
import java.io.Serial;

/**
 * {@code FullTextStringPath} is a full-text indexed text column of SQL Server or of an SQLite FTS5
 * table. {@link #contains(String)} is a full-text search ({@code CONTAINS} on SQL Server, {@code
 * MATCH} on FTS5) instead of {@code LIKE}.
 */
public class FullTextStringPath extends StringPath {

  @Serial private static final long serialVersionUID = 1720531463254196702L;

  public FullTextStringPath(Path<?> parent, String property) {
    super(parent, property);
  }

  public FullTextStringPath(PathMetadata metadata) {
    super(metadata);
  }

  public FullTextStringPath(String variable) {
    super(variable);
  }

  /** A full-text search of this column, in the query syntax of the database */
  @Override
  public BooleanExpression contains(String query) {
    return contains(new BoundText(query));
  }

  @Override
  public BooleanExpression contains(Expression<String> query) {
    return Expressions.booleanOperation(FullTextOps.FULLTEXT_CONTAINS, this, query);
  }

  /** SQL Server {@code FREETEXT}, which matches the meaning of the text rather than its syntax */
  public BooleanExpression freetext(String text) {
    return Expressions.booleanOperation(FullTextOps.FREETEXT, this, new BoundText(text));
  }
}
