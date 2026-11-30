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
import java.util.List;

/**
 * {@code MySQLFullText} creates MySQL and MariaDB {@code MATCH (...) AGAINST (...)} searches. Use
 * it with {@link MySQLFullTextTemplates} or {@link MariaDBFullTextTemplates}. The columns must
 * match a {@code FULLTEXT} index.
 */
public final class MySQLFullText {

  private MySQLFullText() {}

  public static Match match(Path<?>... columns) {
    return new Match(FullTextColumns.of(List.of(columns)));
  }

  /** The column list of a {@code MATCH} search, waiting for its search text and mode */
  public static final class Match {

    private final Expression<Object> columns;

    private Match(Expression<Object> columns) {
      this.columns = columns;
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

    private MatchAgainstExpression against(FullTextOps mode, String text) {
      return new MatchAgainstExpression(mode, columns, new BoundText(text));
    }
  }
}
