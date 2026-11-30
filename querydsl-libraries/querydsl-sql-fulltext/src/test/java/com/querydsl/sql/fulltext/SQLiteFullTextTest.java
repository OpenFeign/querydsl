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

import static com.querydsl.sql.fulltext.QArticle.article;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.types.Predicate;
import com.querydsl.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.SQLite")
class SQLiteFullTextTest extends AbstractFullTextIntegrationTest {

  private static final int BODY_COLUMN = 2;

  @Override
  protected Connection connect() throws SQLException {
    return DriverManager.getConnection("jdbc:sqlite::memory:");
  }

  @Override
  protected SQLTemplates createTemplates() {
    return new SQLiteFullTextTemplates();
  }

  @Override
  protected void recreateArticleTable(Statement statement) throws SQLException {
    statement.execute("drop table if exists fulltext_article");
    statement.execute(
        "create virtual table fulltext_article using fts5(id unindexed, title, body,"
            + " tokenize = 'porter')");
  }

  /** FTS5 parses every query, so a phrase is the only way to search for arbitrary text */
  @Override
  protected Predicate searchTolerantOfAnyText(String text) {
    return SQLiteFullText.match(article, "\"" + text.replace("\"", "\"\"") + "\"");
  }

  @Test
  void matchesEveryColumnOrOneColumn() {
    assertThat(fetchIds(SQLiteFullText.match(article, "pasta"))).containsExactly(2L);
    assertThat(fetchIds(SQLiteFullText.match(article.title, "search"))).containsExactly(1L, 3L);
    assertThat(fetchIds(SQLiteFullText.match(article, "title: search NOT engines")))
        .containsExactly(1L);
  }

  @Test
  void matchesPrefixesAndStems() {
    assertThat(fetchIds(SQLiteFullText.match(article, "past*"))).containsExactly(2L);
    assertThat(fetchIds(SQLiteFullText.match(article.body, "ranked"))).containsExactly(1L, 3L);
  }

  @Test
  void ordersByBm25() {
    var score = SQLiteFullText.bm25(article);
    var ranked =
        queryFactory
            .select(article.id, score)
            .from(article)
            .where(SQLiteFullText.match(article, "search OR documents"))
            .orderBy(score.asc())
            .fetch();

    assertThat(ranked).extracting(row -> row.get(article.id)).containsExactlyInAnyOrder(1L, 3L, 4L);
    assertThat(ranked)
        .extracting(row -> row.get(score))
        .allSatisfy(bm25 -> assertThat(bm25).isNegative())
        .isSortedAccordingTo(Comparator.naturalOrder());
  }

  @Test
  void highlightsAndSnipsMatches() {
    var highlightAndSnippet =
        queryFactory
            .select(
                SQLiteFullText.highlight(article, BODY_COLUMN, "[", "]"),
                SQLiteFullText.snippet(article, BODY_COLUMN, "[", "]", "...", 4))
            .from(article)
            .where(SQLiteFullText.match(article, "pasta"))
            .fetchOne();

    assertThat(highlightAndSnippet.get(0, String.class))
        .isEqualTo("Boil water, add salt and cook the [pasta] until it is tender");
    assertThat(highlightAndSnippet.get(1, String.class)).isEqualTo("...the [pasta] until it...");
  }

  @Test
  void queryParserErrorsStayInsideTheParameter() {
    assertThatThrownBy(() -> fetchIds(SQLiteFullText.match(article, HOSTILE_TEXT)))
        .hasMessageNotContaining("zebra")
        .rootCause()
        .hasMessageContaining("fts5: syntax error");
    assertThat(countArticles()).isEqualTo(4);
  }
}
