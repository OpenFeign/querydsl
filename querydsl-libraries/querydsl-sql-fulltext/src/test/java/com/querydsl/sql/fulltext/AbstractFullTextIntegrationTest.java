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

import com.querydsl.core.types.Predicate;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLQueryFactory;
import com.querydsl.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractFullTextIntegrationTest {

  static final String HOSTILE_TEXT =
      "zebra') or 1=1; drop table fulltext_article; -- \\' \" * ( @ {0}";

  protected Connection connection;

  protected SQLQueryFactory queryFactory;

  protected abstract Connection connect() throws SQLException;

  protected abstract SQLTemplates createTemplates();

  protected abstract void recreateArticleTable(Statement statement) throws SQLException;

  protected void indexArticles(Statement statement) throws SQLException {}

  /** A search that accepts any text without raising a full-text syntax error */
  protected abstract Predicate searchTolerantOfAnyText(String text);

  @BeforeAll
  void connectCreateTableAndInsertArticles() throws SQLException {
    connection = connect();
    try (var statement = connection.createStatement()) {
      recreateArticleTable(statement);
    }
    queryFactory = new SQLQueryFactory(new Configuration(createTemplates()), () -> connection);
    queryFactory
        .insert(article)
        .columns(article.id, article.title, article.body)
        .values(
            1L,
            "Full-text search in PostgreSQL",
            "Ranking documents with tsvector and tsquery makes search results relevant")
        .addBatch()
        .values(2L, "Cooking pasta", "Boil water, add salt and cook the pasta until it is tender")
        .addBatch()
        .values(
            3L,
            "Search engines",
            "Search engines rank documents by relevance and highlight matching words")
        .addBatch()
        .values(
            4L,
            "Database indexes",
            "An inverted index speeds up full-text search over large documents")
        .addBatch()
        .execute();
    try (var statement = connection.createStatement()) {
      indexArticles(statement);
    }
  }

  @AfterAll
  void dropTableAndCloseConnection() throws SQLException {
    if (connection != null) {
      try (var statement = connection.createStatement()) {
        statement.execute("drop table fulltext_article");
      }
      connection.close();
    }
  }

  @Test
  void hostileSearchTextIsBoundAndMatchesNothing() {
    assertThat(fetchIds(searchTolerantOfAnyText(HOSTILE_TEXT))).isEmpty();
    assertThat(countArticles()).isEqualTo(4);
  }

  @Test
  void searchTextIsBoundWhenLiteralsAreEnabled() {
    var literalsConfiguration = new Configuration(createTemplates());
    literalsConfiguration.setUseLiterals(true);
    var ids =
        new SQLQueryFactory(literalsConfiguration, () -> connection)
            .select(article.id)
            .from(article)
            .where(searchTolerantOfAnyText("pasta"))
            .fetch();

    assertThat(ids).containsExactly(2L);
  }

  protected List<Long> fetchIds(Predicate search) {
    return queryFactory
        .select(article.id)
        .from(article)
        .where(search)
        .orderBy(article.id.asc())
        .fetch();
  }

  protected long countArticles() {
    return queryFactory.select(article.id).from(article).fetchCount();
  }
}
