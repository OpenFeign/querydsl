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
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import org.junit.jupiter.api.Test;

abstract class AbstractMatchAgainstTest extends AbstractFullTextIntegrationTest {

  @Override
  protected void recreateArticleTable(Statement statement) throws SQLException {
    statement.execute("drop table if exists fulltext_article");
    statement.execute(
        """
        create table fulltext_article (
          id bigint primary key,
          title varchar(200),
          body text,
          fulltext index fulltext_article_title_body (title, body),
          fulltext index fulltext_article_body (body)) engine = InnoDB
        """);
  }

  @Override
  protected Predicate searchTolerantOfAnyText(String text) {
    return MySQLFullText.match(article.title, article.body).inNaturalLanguageMode(text);
  }

  @Test
  void naturalLanguageModeMatchesWords() {
    assertThat(fetchIds(MySQLFullText.match(article.body).inNaturalLanguageMode("tender water")))
        .containsExactly(2L);
  }

  @Test
  void booleanModeUnderstandsOperators() {
    var titleAndBody = MySQLFullText.match(article.title, article.body);

    assertThat(fetchIds(titleAndBody.inBooleanMode("+search -engines"))).containsExactly(1L, 4L);
    assertThat(fetchIds(titleAndBody.inBooleanMode("past*"))).containsExactly(2L);
    assertThat(fetchIds(titleAndBody.inBooleanMode("\"search engines\""))).containsExactly(3L);
  }

  @Test
  void ordersByRelevance() {
    var search = MySQLFullText.match(article.title, article.body).inNaturalLanguageMode("search");
    var relevance = search.relevance();
    var ranked =
        queryFactory
            .select(article.id, relevance)
            .from(article)
            .where(search)
            .orderBy(relevance.desc(), article.id.asc())
            .fetch();

    assertThat(ranked).extracting(row -> row.get(article.id)).containsExactlyInAnyOrder(1L, 3L, 4L);
    assertThat(ranked)
        .extracting(row -> row.get(relevance))
        .allSatisfy(score -> assertThat(score).isPositive())
        .isSortedAccordingTo(Comparator.reverseOrder());
  }

  @Test
  void relevanceIsZeroForRowsThatDoNotMatch() {
    var relevance = MySQLFullText.match(article.body).inBooleanMode("pasta").relevance();

    assertThat(queryFactory.select(relevance).from(article).where(article.id.eq(4L)).fetchOne())
        .isZero();
  }

  @Test
  void queryExpansionFindsTheDirectMatchFirst() {
    var search = MySQLFullText.match(article.title, article.body).withQueryExpansion("pasta");
    var ids =
        queryFactory
            .select(article.id)
            .from(article)
            .where(search)
            .orderBy(search.relevance().desc())
            .fetch();

    assertThat(ids).first().isEqualTo(2L);
  }
}
