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
import com.querydsl.core.types.dsl.NumberExpression;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * A MySQL or MariaDB {@code FULLTEXT} index, searched with {@code MATCH (...) AGAINST (...)}. The
 * columns must be exactly the columns of the index.
 */
public class FullTextIndex implements Serializable {

  @Serial private static final long serialVersionUID = -2218346302419516387L;

  private final Expression<Object> columns;

  public FullTextIndex(Path<?>... columns) {
    this.columns = FullTextColumns.of(List.of(columns));
  }

  public MatchAgainstExpression inNaturalLanguageMode(String text) {
    return against(FullTextOps.MATCH_AGAINST_NATURAL_LANGUAGE, text);
  }

  public MatchAgainstExpression inBooleanMode(String text) {
    return against(FullTextOps.MATCH_AGAINST_BOOLEAN, text);
  }

  public MatchAgainstExpression withQueryExpansion(String text) {
    return against(FullTextOps.MATCH_AGAINST_QUERY_EXPANSION, text);
  }

  /** The natural language relevance of the text, zero for rows that do not match */
  public NumberExpression<Double> relevance(String text) {
    return inNaturalLanguageMode(text).relevance();
  }

  private MatchAgainstExpression against(FullTextOps mode, String text) {
    return new MatchAgainstExpression(mode, columns, new BoundText(text));
  }
}
