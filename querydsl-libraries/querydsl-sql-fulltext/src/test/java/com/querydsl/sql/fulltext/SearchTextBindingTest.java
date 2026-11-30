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

import static com.querydsl.sql.fulltext.FullTextSerializationTest.whereBindings;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.Predicate;
import com.querydsl.sql.SQLTemplates;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SearchTextBindingTest {

  static final String HOSTILE_TEXT =
      "fox') or 1=1; drop table fulltext_article; -- \\' \" * + - ~ < > ( ) @ : NEAR( } {0}";

  private static final QArticle article = new QArticle("a");

  private static final List<Map.Entry<SQLTemplates, Predicate>> SEARCHES =
      List.of(
          Map.entry(
              PostgreSQLFullTextTemplates.DEFAULT,
              article.bodyVector.websearch("english", HOSTILE_TEXT)),
          Map.entry(PostgreSQLFullTextTemplates.DEFAULT, article.searchVector.query(HOSTILE_TEXT)),
          Map.entry(
              MySQLFullTextTemplates.DEFAULT, article.ftTitleBody.inBooleanMode(HOSTILE_TEXT)),
          Map.entry(
              MariaDBFullTextTemplates.DEFAULT, article.ftBody.inNaturalLanguageMode(HOSTILE_TEXT)),
          Map.entry(
              SQLServerFullTextTemplates.DEFAULT, article.fullTextIndex.contains(HOSTILE_TEXT)),
          Map.entry(SQLServerFullTextTemplates.DEFAULT, article.body.contains(HOSTILE_TEXT)),
          Map.entry(SQLServerFullTextTemplates.DEFAULT, article.body.freetext(HOSTILE_TEXT)),
          Map.entry(SQLiteFullTextTemplates.DEFAULT, article.fts5.match(HOSTILE_TEXT)),
          Map.entry(SQLiteFullTextTemplates.DEFAULT, article.title.contains(HOSTILE_TEXT)));

  @Test
  void bindsSearchTextAsParameter() {
    for (var search : SEARCHES) {
      assertBound(search.getKey(), search.getValue(), false);
    }
  }

  @Test
  void bindsSearchTextAsParameterEvenWhenLiteralsAreEnabled() {
    for (var search : SEARCHES) {
      assertBound(search.getKey(), search.getValue(), true);
    }
  }

  private static void assertBound(SQLTemplates templates, Predicate search, boolean literals) {
    var bindings = whereBindings(templates, search, literals);
    assertThat(bindings.getSQL()).contains("?").doesNotContain("fox").doesNotContain("drop");
    assertThat(bindings.getNullFriendlyBindings()).containsExactly(HOSTILE_TEXT);
  }
}
