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
import java.util.HashMap;
import java.util.Map;

/**
 * Full-text operator templates for each database. These help compose SQLTemplates that support
 * full-text search.
 */
public final class FullTextSqlPatterns {

  private FullTextSqlPatterns() {}

  public static Map<Operator, String> createPostgreSQLOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(FullTextOps.TO_TSVECTOR, "to_tsvector({0})");
    operatorTemplates.put(FullTextOps.TO_TSVECTOR_WITH_CONFIG, "to_tsvector({0}, {1})");
    operatorTemplates.put(FullTextOps.TO_TSQUERY, "to_tsquery({0})");
    operatorTemplates.put(FullTextOps.TO_TSQUERY_WITH_CONFIG, "to_tsquery({0}, {1})");
    operatorTemplates.put(FullTextOps.PLAINTO_TSQUERY, "plainto_tsquery({0})");
    operatorTemplates.put(FullTextOps.PLAINTO_TSQUERY_WITH_CONFIG, "plainto_tsquery({0}, {1})");
    operatorTemplates.put(FullTextOps.PHRASETO_TSQUERY, "phraseto_tsquery({0})");
    operatorTemplates.put(FullTextOps.PHRASETO_TSQUERY_WITH_CONFIG, "phraseto_tsquery({0}, {1})");
    operatorTemplates.put(FullTextOps.WEBSEARCH_TO_TSQUERY, "websearch_to_tsquery({0})");
    operatorTemplates.put(
        FullTextOps.WEBSEARCH_TO_TSQUERY_WITH_CONFIG, "websearch_to_tsquery({0}, {1})");
    operatorTemplates.put(FullTextOps.TS_MATCH, "{0} @@ {1}");
    operatorTemplates.put(FullTextOps.TS_RANK, "ts_rank({0}, {1})");
    operatorTemplates.put(FullTextOps.TS_RANK_NORMALIZED, "ts_rank({0}, {1}, {2})");
    operatorTemplates.put(FullTextOps.TS_RANK_CD, "ts_rank_cd({0}, {1})");
    operatorTemplates.put(FullTextOps.TS_RANK_CD_NORMALIZED, "ts_rank_cd({0}, {1}, {2})");
    operatorTemplates.put(FullTextOps.TS_HEADLINE, "ts_headline({0}, {1})");
    operatorTemplates.put(FullTextOps.TS_HEADLINE_WITH_CONFIG, "ts_headline({0}, {1}, {2})");
    operatorTemplates.put(
        FullTextOps.TS_HEADLINE_WITH_CONFIG_AND_OPTIONS, "ts_headline({0}, {1}, {2}, {3})");
    return operatorTemplates;
  }

  /** MySQL and MariaDB share the {@code MATCH ... AGAINST} syntax */
  public static Map<Operator, String> createMySQLOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(
        FullTextOps.MATCH_AGAINST_NATURAL_LANGUAGE,
        "match({0}) against ({1} in natural language mode)");
    operatorTemplates.put(
        FullTextOps.MATCH_AGAINST_BOOLEAN, "match({0}) against ({1} in boolean mode)");
    operatorTemplates.put(
        FullTextOps.MATCH_AGAINST_QUERY_EXPANSION, "match({0}) against ({1} with query expansion)");
    return operatorTemplates;
  }

  public static Map<Operator, String> createSQLServerOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(FullTextOps.FULLTEXT_CONTAINS, "contains({0}, {1})");
    operatorTemplates.put(FullTextOps.CONTAINS, "contains(({0}), {1})");
    operatorTemplates.put(FullTextOps.FREETEXT, "freetext(({0}), {1})");
    operatorTemplates.put(FullTextOps.FULLTEXT_TABLE_ARGUMENTS, "{0}, ({1}), {2}");
    return operatorTemplates;
  }

  public static Map<Operator, String> createSQLiteOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(FullTextOps.FULLTEXT_CONTAINS, "{0} match {1}");
    operatorTemplates.put(FullTextOps.FTS5_MATCH, "{0} match {1}");
    operatorTemplates.put(FullTextOps.FTS5_BM25, "bm25({0})");
    operatorTemplates.put(FullTextOps.FTS5_HIGHLIGHT, "highlight({0}, {1}, {2}, {3})");
    operatorTemplates.put(FullTextOps.FTS5_SNIPPET, "snippet({0}, {1}, {2}, {3}, {4}, {5})");
    return operatorTemplates;
  }
}
