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

import static com.querydsl.sql.fulltext.PostgreSQLFullText.phraseToTsQuery;
import static com.querydsl.sql.fulltext.PostgreSQLFullText.plainToTsQuery;
import static com.querydsl.sql.fulltext.PostgreSQLFullText.toTsQuery;
import static com.querydsl.sql.fulltext.PostgreSQLFullText.toTsVector;
import static com.querydsl.sql.fulltext.PostgreSQLFullText.tsHeadline;
import static com.querydsl.sql.fulltext.PostgreSQLFullText.websearchToTsQuery;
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

@Tag("com.querydsl.core.testutil.PostgreSQL")
class PostgreSQLFullTextTest extends AbstractFullTextIntegrationTest {

  static Connection openConnection() throws SQLException {
    return DriverManager.getConnection(
        "jdbc:postgresql://localhost:5433/querydsl", "querydsl", "querydsl");
  }

  static void recreateArticleTableWithSearchVector(Statement statement) throws SQLException {
    statement.execute("drop table if exists fulltext_article");
    statement.execute(
        """
        create table fulltext_article (
          id bigint primary key,
          title varchar(200),
          body text,
          search_vector tsvector generated always as
            (to_tsvector('english', coalesce(title, '') || ' ' || coalesce(body, ''))) stored)
        """);
    statement.execute(
        "create index fulltext_article_search_vector on fulltext_article using gin"
            + " (search_vector)");
    statement.execute(
        "create index fulltext_article_body on fulltext_article using gin"
            + " (to_tsvector('english', body))");
  }

  @Override
  protected Connection connect() throws SQLException {
    return openConnection();
  }

  @Override
  protected SQLTemplates createTemplates() {
    return new PostgreSQLFullTextTemplates();
  }

  @Override
  protected void recreateArticleTable(Statement statement) throws SQLException {
    recreateArticleTableWithSearchVector(statement);
  }

  @Override
  protected Predicate searchTolerantOfAnyText(String text) {
    return article.searchVector.matches(websearchToTsQuery("english", text));
  }

  @Test
  void matchesGeneratedSearchVectorColumn() {
    assertThat(fetchIds(article.searchVector.matches(plainToTsQuery("english", "pasta"))))
        .containsExactly(2L);
  }

  @Test
  void matchesExpressionIndexWithStemming() {
    var ranked = plainToTsQuery("english", "ranked documents");

    assertThat(fetchIds(toTsVector("english", article.body).matches(ranked)))
        .containsExactly(1L, 3L);
  }

  @Test
  void toTsQueryUsesOperators() {
    assertThat(fetchIds(article.searchVector.matches(toTsQuery("english", "pasta | inverted"))))
        .containsExactly(2L, 4L);
    assertThat(fetchIds(article.searchVector.matches(toTsQuery("english", "search & !engine"))))
        .containsExactly(1L, 4L);
  }

  @Test
  void phraseToTsQueryMatchesAdjacentWords() {
    assertThat(fetchIds(article.searchVector.matches(phraseToTsQuery("english", "search engines"))))
        .containsExactly(3L);
  }

  @Test
  void websearchToTsQueryUnderstandsQuotesAndMinus() {
    assertThat(fetchIds(searchTolerantOfAnyText("\"search engines\" -pasta"))).containsExactly(3L);
    assertThat(fetchIds(searchTolerantOfAnyText("search -engines"))).containsExactly(1L, 4L);
  }

  @Test
  void ordersByRank() {
    var query = websearchToTsQuery("english", "documents search");
    var rank = article.searchVector.rank(query);
    var ranked =
        queryFactory
            .select(article.id, rank)
            .from(article)
            .where(article.searchVector.matches(query))
            .orderBy(rank.desc(), article.id.asc())
            .fetch();

    assertThat(ranked).extracting(row -> row.get(article.id)).containsExactlyInAnyOrder(1L, 3L, 4L);
    assertThat(ranked)
        .extracting(row -> row.get(rank))
        .allSatisfy(score -> assertThat(score).isPositive())
        .isSortedAccordingTo(Comparator.reverseOrder());
  }

  @Test
  void normalizedRanksAreBetweenZeroAndOne() {
    var query = websearchToTsQuery("english", "search");
    var ranks =
        queryFactory
            .select(article.searchVector.rankCd(query, 32))
            .from(article)
            .where(article.searchVector.matches(query))
            .fetch();

    assertThat(ranks).hasSize(3).allSatisfy(rank -> assertThat(rank).isStrictlyBetween(0f, 1f));
    assertThat(
            queryFactory
                .select(article.searchVector.rank(query, 32))
                .from(article)
                .where(article.id.eq(2L))
                .fetchOne())
        .isZero();
    assertThat(
            queryFactory
                .select(article.searchVector.rankCd(query))
                .from(article)
                .where(article.id.eq(3L))
                .fetchOne())
        .isPositive();
  }

  @Test
  void highlightsMatchesWithTsHeadline() {
    var headline =
        queryFactory
            .select(
                tsHeadline(
                    "english",
                    article.body,
                    plainToTsQuery("english", "pasta"),
                    "StartSel=<b>, StopSel=</b>"))
            .from(article)
            .where(article.id.eq(2L))
            .fetchOne();

    assertThat(headline)
        .isEqualTo("Boil water, add salt and cook the <b>pasta</b> until it is tender");
  }

  @Test
  void selectsSearchVectorAsText() {
    var searchVector =
        queryFactory.select(article.searchVector).from(article).where(article.id.eq(2L)).fetchOne();

    assertThat(searchVector)
        .isEqualTo(
            new TsVector(
                "'add':5 'boil':3 'cook':1,8 'pasta':2,10 'salt':6 'tender':14 'water':4"));
  }

  @Test
  void tsQuerySyntaxErrorsStayInsideTheParameter() {
    assertThatThrownBy(
            () -> fetchIds(article.searchVector.matches(toTsQuery("english", HOSTILE_TEXT))))
        .hasMessageNotContaining("zebra")
        .rootCause()
        .hasMessageContaining("syntax error in tsquery");
    assertThat(countArticles()).isEqualTo(4);
  }
}
