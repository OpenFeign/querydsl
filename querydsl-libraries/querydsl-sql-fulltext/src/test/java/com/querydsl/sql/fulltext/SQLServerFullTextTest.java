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
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.querydsl.core.types.Predicate;
import com.querydsl.sql.SQLTemplates;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Needs the SQL Server Full-Text Search feature ({@code mssql-server-fts}), which the stock
 * container image does not include. Without it the tests are skipped.
 */
@Tag("com.querydsl.core.testutil.SQLServer")
class SQLServerFullTextTest extends AbstractFullTextIntegrationTest {

  private static final String SERVER =
      "jdbc:sqlserver://localhost:1433;trustServerCertificate=true;databaseName=";

  @Override
  protected Connection connect() throws SQLException {
    try (var master = DriverManager.getConnection(SERVER + "master", "sa", "Password1!");
        var statement = master.createStatement();
        var installed = statement.executeQuery("select serverproperty('IsFullTextInstalled')")) {
      installed.next();
      assumeTrue(installed.getInt(1) == 1, "SQL Server Full-Text Search is not installed");
      statement.execute("if db_id('querydsl_fulltext') is null create database querydsl_fulltext");
    }
    return DriverManager.getConnection(SERVER + "querydsl_fulltext", "sa", "Password1!");
  }

  @Override
  protected SQLTemplates createTemplates() {
    return new SQLServerFullTextTemplates();
  }

  @Override
  protected void recreateArticleTable(Statement statement) throws SQLException {
    statement.execute("drop table if exists fulltext_article");
    statement.execute(
        """
        create table fulltext_article (
          id bigint not null constraint pk_fulltext_article primary key,
          title nvarchar(200),
          body nvarchar(max))
        """);
  }

  @Override
  protected void indexArticles(Statement statement) throws SQLException {
    statement.execute(
        "if not exists (select 1 from sys.fulltext_catalogs where name = 'fulltext_catalog')"
            + " create fulltext catalog fulltext_catalog");
    statement.execute(
        "create fulltext index on fulltext_article (title language 1033, body language 1033)"
            + " key index pk_fulltext_article on fulltext_catalog with change_tracking auto");
    var deadline = Instant.now().plus(Duration.ofMinutes(2));
    while (!populated(statement)) {
      if (Instant.now().isAfter(deadline)) {
        throw new IllegalStateException("Full-text index population did not finish");
      }
      try {
        Thread.sleep(250);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException(e);
      }
    }
  }

  private static boolean populated(Statement statement) throws SQLException {
    try (var status =
        statement.executeQuery(
            "select objectpropertyex(object_id('fulltext_article'),"
                + " 'TableFullTextPopulateStatus'), objectpropertyex(object_id('fulltext_article'),"
                + " 'TableFullTextItemCount')")) {
      status.next();
      return status.getInt(1) == 0 && status.getInt(2) == 4;
    }
  }

  @Override
  protected Predicate searchTolerantOfAnyText(String text) {
    return SQLServerFullText.freetext(List.of(article.title, article.body), text);
  }

  @Test
  void containsMatchesWordsAndPrefixPhrases() {
    assertThat(fetchIds(SQLServerFullText.contains(article.body, "pasta"))).containsExactly(2L);
    assertThat(
            fetchIds(
                SQLServerFullText.contains(
                    List.of(article.title, article.body), "\"search engine*\"")))
        .containsExactly(3L);
    assertThat(fetchIds(SQLServerFullText.contains(article.body, "search AND NOT engines")))
        .containsExactly(1L, 4L);
  }

  @Test
  void containsMatchesInflectionalForms() {
    assertThat(fetchIds(SQLServerFullText.contains(article.body, "FORMSOF(INFLECTIONAL, rank)")))
        .containsExactly(1L, 3L);
  }

  @Test
  void freetextMatchesMeaning() {
    assertThat(fetchIds(SQLServerFullText.freetext(article.body, "cooked"))).containsExactly(2L);
  }

  @Test
  void containsTableRanksMatches() {
    var matches =
        SQLServerFullText.containsTable(
            article, List.of(article.title, article.body), "search OR documents", "ft");
    var ranked =
        queryFactory
            .select(article.id, matches.rank())
            .from(article)
            .innerJoin(matches.function(), matches.alias())
            .on(matches.key(Long.class).eq(article.id))
            .orderBy(matches.rank().desc(), article.id.asc())
            .fetch();

    assertThat(ranked).extracting(row -> row.get(article.id)).containsExactlyInAnyOrder(1L, 3L, 4L);
    assertThat(ranked)
        .extracting(row -> row.get(matches.rank()))
        .allSatisfy(rank -> assertThat(rank).isPositive())
        .isSortedAccordingTo(Comparator.reverseOrder());
  }

  @Test
  void freetextTableRanksMatches() {
    var matches =
        SQLServerFullText.freetextTable(article, List.of(article.body), "boiling water", "ft");
    var ids =
        queryFactory
            .select(article.id)
            .from(article)
            .innerJoin(matches.function(), matches.alias())
            .on(matches.key(Long.class).eq(article.id))
            .fetch();

    assertThat(ids).containsExactly(2L);
  }

  @Test
  void containsSyntaxErrorsStayInsideTheParameter() {
    assertThatThrownBy(() -> fetchIds(SQLServerFullText.contains(article.body, HOSTILE_TEXT)))
        .hasMessageNotContaining("zebra")
        .rootCause()
        .hasMessageContaining("full-text search condition");
    assertThat(countArticles()).isEqualTo(4);
  }
}
