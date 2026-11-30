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

import com.querydsl.core.types.Operator;

/** {@code FullTextOps} provides {@link Operator} instances for full-text search */
public enum FullTextOps implements Operator {
  TO_TSVECTOR(TsVector.class),
  TO_TSVECTOR_WITH_CONFIG(TsVector.class),
  TO_TSQUERY(String.class),
  TO_TSQUERY_WITH_CONFIG(String.class),
  PLAINTO_TSQUERY(String.class),
  PLAINTO_TSQUERY_WITH_CONFIG(String.class),
  PHRASETO_TSQUERY(String.class),
  PHRASETO_TSQUERY_WITH_CONFIG(String.class),
  WEBSEARCH_TO_TSQUERY(String.class),
  WEBSEARCH_TO_TSQUERY_WITH_CONFIG(String.class),
  TS_MATCH(Boolean.class),
  TS_RANK(Float.class),
  TS_RANK_NORMALIZED(Float.class),
  TS_RANK_CD(Float.class),
  TS_RANK_CD_NORMALIZED(Float.class),
  TS_HEADLINE(String.class),
  TS_HEADLINE_WITH_CONFIG(String.class),
  TS_HEADLINE_WITH_CONFIG_AND_OPTIONS(String.class),

  MATCH_AGAINST_NATURAL_LANGUAGE(Object.class),
  MATCH_AGAINST_BOOLEAN(Object.class),
  MATCH_AGAINST_QUERY_EXPANSION(Object.class),

  FULLTEXT_CONTAINS(Boolean.class),
  CONTAINS(Boolean.class),
  FREETEXT(Boolean.class),
  FULLTEXT_TABLE_ARGUMENTS(Object.class),

  FTS5_MATCH(Boolean.class),
  FTS5_BM25(Double.class),
  FTS5_HIGHLIGHT(String.class),
  FTS5_SNIPPET(String.class);

  private final Class<?> type;

  FullTextOps(Class<?> type) {
    this.type = type;
  }

  @Override
  public Class<?> getType() {
    return type;
  }
}
