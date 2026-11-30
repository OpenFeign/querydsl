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
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.RelationalPathBase;
import com.querydsl.sql.SQLBindings;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.SQLServer2012Templates;
import com.querydsl.sql.SQLTemplates;
import java.util.List;
import org.junit.jupiter.api.Test;

class FullTextSerializationTest {

  private static final QArticle article = new QArticle("a");

  @Test
  void rendersPostgreSQLTextSearchFunctions() {
    SQLTemplates templates = PostgreSQLFullTextTemplates.DEFAULT;

    assertThat(selectSql(templates, toTsVector(article.body))).isEqualTo("to_tsvector(a.body)");
    assertThat(selectSql(templates, toTsVector("english", article.body)))
        .isEqualTo("to_tsvector('english'::regconfig, a.body)");
    assertThat(selectSql(templates, toTsQuery("fox & dog"))).isEqualTo("to_tsquery(?)");
    assertThat(selectSql(templates, toTsQuery("pg_catalog.simple", "fox")))
        .isEqualTo("to_tsquery('pg_catalog.simple'::regconfig, ?)");
    assertThat(selectSql(templates, plainToTsQuery("fox"))).isEqualTo("plainto_tsquery(?)");
    assertThat(selectSql(templates, plainToTsQuery("english", "fox")))
        .isEqualTo("plainto_tsquery('english'::regconfig, ?)");
    assertThat(selectSql(templates, phraseToTsQuery("fox"))).isEqualTo("phraseto_tsquery(?)");
    assertThat(selectSql(templates, phraseToTsQuery("english", "fox")))
        .isEqualTo("phraseto_tsquery('english'::regconfig, ?)");
    assertThat(selectSql(templates, websearchToTsQuery("fox")))
        .isEqualTo("websearch_to_tsquery(?)");
    assertThat(selectSql(templates, websearchToTsQuery("english", "fox")))
        .isEqualTo("websearch_to_tsquery('english'::regconfig, ?)");
  }

  @Test
  void rendersPostgreSQLMatchRankAndHeadline() {
    SQLTemplates templates = PostgreSQLFullTextTemplates.DEFAULT;
    var query = websearchToTsQuery("english", "fox");

    assertThat(whereSql(templates, article.searchVector.matches(query)))
        .isEqualTo("a.search_vector @@ websearch_to_tsquery('english'::regconfig, ?)");
    assertThat(selectSql(templates, article.searchVector.rank(query)))
        .isEqualTo("ts_rank(a.search_vector, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, article.searchVector.rank(query, 32)))
        .isEqualTo("ts_rank(a.search_vector, websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(selectSql(templates, article.searchVector.rankCd(query)))
        .isEqualTo("ts_rank_cd(a.search_vector, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, article.searchVector.rankCd(query, 1)))
        .isEqualTo("ts_rank_cd(a.search_vector, websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(selectSql(templates, tsHeadline(article.body, query)))
        .isEqualTo("ts_headline(a.body, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, tsHeadline("english", article.body, query)))
        .isEqualTo(
            "ts_headline('english'::regconfig, a.body,"
                + " websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, tsHeadline("english", article.body, query, "MaxWords=5")))
        .isEqualTo(
            "ts_headline('english'::regconfig, a.body,"
                + " websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(TsVectorType.DEFAULT.getLiteral(new TsVector("'it''s':1 'fox':2")))
        .isEqualTo("'''it''''s'':1 ''fox'':2'::tsvector");
  }

  @Test
  void rejectsTextSearchConfigurationsThatAreNotPlainNames() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> toTsVector("english'::regconfig, body) --", article.body))
        .withMessageContaining("Invalid text search configuration name");
    assertThatIllegalArgumentException().isThrownBy(() -> websearchToTsQuery("", "fox"));
    assertThatIllegalArgumentException().isThrownBy(() -> plainToTsQuery("a.b.c", "fox"));
  }

  @Test
  void rendersMySQLMatchAgainstModes() {
    SQLTemplates templates = MySQLFullTextTemplates.DEFAULT;
    var title = MySQLFullText.match(article.title);
    var titleAndBody = MySQLFullText.match(article.title, article.body);

    assertThat(whereSql(templates, title.inNaturalLanguageMode("fox")))
        .isEqualTo("match(a.title) against (? in natural language mode)");
    assertThat(whereSql(templates, titleAndBody.inBooleanMode("+fox -dog")))
        .isEqualTo("match(a.title, a.body) against (? in boolean mode)");
    assertThat(whereSql(templates, titleAndBody.withQueryExpansion("fox")))
        .isEqualTo("match(a.title, a.body) against (? with query expansion)");
    assertThat(selectSql(templates, titleAndBody.inBooleanMode("fox").relevance()))
        .isEqualTo("match(a.title, a.body) against (? in boolean mode)");
    assertThat(selectSql(MariaDBFullTextTemplates.DEFAULT, title.inBooleanMode("fox").relevance()))
        .isEqualTo("match(a.title) against (? in boolean mode)");
  }

  @Test
  void rendersSQLServerPredicates() {
    SQLTemplates templates = SQLServerFullTextTemplates.DEFAULT;

    assertThat(whereSql(templates, SQLServerFullText.contains(article.body, "\"fox*\"")))
        .isEqualTo("contains((a.body), ?)");
    assertThat(
            whereSql(
                templates, SQLServerFullText.contains(List.of(article.title, article.body), "fox")))
        .isEqualTo("contains((a.title, a.body), ?)");
    assertThat(whereSql(templates, SQLServerFullText.freetext(article.body, "quick fox")))
        .isEqualTo("freetext((a.body), ?)");
    assertThat(
            whereSql(
                templates,
                SQLServerFullText.freetext(List.of(article.title, article.body), "quick fox")))
        .isEqualTo("freetext((a.title, a.body), ?)");
  }

  @Test
  void rendersSQLServerFullTextTables() {
    var containsTable =
        SQLServerFullText.containsTable(article, List.of(article.body), "fox", "ft");
    var bindings =
        new SQLQuery<Void>(new Configuration(SQLServerFullTextTemplates.DEFAULT))
            .select(article.title, containsTable.rank())
            .from(article)
            .innerJoin(containsTable.function(), containsTable.alias())
            .on(containsTable.key(Long.class).eq(article.id))
            .orderBy(containsTable.rank().desc())
            .getSQL();

    assertThat(bindings.getSQL())
        .isEqualTo(
            """
            select a.title, ft.RANK
            from fulltext_article a
            inner join containstable([fulltext_article], ([body]), ?) as ft
            on ft."KEY" = a.id
            order by ft.RANK desc\
            """);
    assertThat(bindings.getNullFriendlyBindings()).containsExactly("fox");

    var freetextTable =
        SQLServerFullText.freetextTable(
            new RelationalPathBase<>(Object.class, "b", "dbo", "odd]name"),
            List.of(article.title, article.body),
            "fox",
            "ft");
    assertThat(
            new SQLQuery<Void>(new Configuration(SQLServerFullTextTemplates.DEFAULT))
                .select(freetextTable.rank())
                .from(article)
                .join(freetextTable.function(), freetextTable.alias())
                .getSQL()
                .getSQL())
        .isEqualTo(
            """
            select ft.RANK
            from fulltext_article a
            join freetexttable([dbo].[odd]]name], ([title], [body]), ?) as ft\
            """);
  }

  @Test
  void rendersSQLiteFts5Functions() {
    SQLTemplates templates = SQLiteFullTextTemplates.DEFAULT;

    assertThat(whereSql(templates, SQLiteFullText.match(article, "fox OR dog")))
        .isEqualTo("a.fulltext_article match ?");
    assertThat(whereSql(templates, SQLiteFullText.match(article.body, "fox")))
        .isEqualTo("a.body match ?");
    assertThat(selectSql(templates, SQLiteFullText.bm25(article)))
        .isEqualTo("bm25(a.fulltext_article)");
    assertThat(selectSql(templates, SQLiteFullText.highlight(article, 2, "<b>", "</b>")))
        .isEqualTo("highlight(a.fulltext_article, ?, ?, ?)");
    assertThat(selectSql(templates, SQLiteFullText.snippet(article, -1, "<b>", "</b>", "...", 8)))
        .isEqualTo("snippet(a.fulltext_article, ?, ?, ?, ?, ?)");
  }

  @Test
  void failsClearlyOnDialectsWithoutTheFunction() {
    var postgresMatch = toTsVector("english", article.body).matches(plainToTsQuery("fox"));
    var mysqlMatch = MySQLFullText.match(article.body).inBooleanMode("fox");
    var sqlServerContains = SQLServerFullText.contains(article.body, "fox");

    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(MySQLFullTextTemplates.DEFAULT, postgresMatch))
        .withMessageContaining("No pattern found for TS_MATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(new PostgreSQLTemplates(), postgresMatch))
        .withMessageContaining("No pattern found for TS_MATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(PostgreSQLFullTextTemplates.DEFAULT, mysqlMatch))
        .withMessageContaining("No pattern found for MATCH_AGAINST_BOOLEAN");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(new MySQLTemplates(), mysqlMatch))
        .withMessageContaining("No pattern found for MATCH_AGAINST_BOOLEAN");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(new SQLServer2012Templates(), sqlServerContains))
        .withMessageContaining("No pattern found for CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(SQLiteFullTextTemplates.DEFAULT, sqlServerContains))
        .withMessageContaining("No pattern found for CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> whereSql(PostgreSQLFullTextTemplates.DEFAULT, SQLiteFullText.match(article, "x")))
        .withMessageContaining("No pattern found for FTS5_MATCH");
  }

  static String selectSql(SQLTemplates templates, Expression<?> expression) {
    var sql = query(templates, false).select(expression).from(article).getSQL().getSQL();
    return sql.substring("select ".length(), sql.indexOf("\nfrom"));
  }

  static String whereSql(SQLTemplates templates, Predicate predicate) {
    return whereBindings(templates, predicate, false).getSQL();
  }

  static SQLBindings whereBindings(SQLTemplates templates, Predicate predicate, boolean literals) {
    var bindings =
        query(templates, literals).select(article.id).from(article).where(predicate).getSQL();
    var sql = bindings.getSQL();
    return new SQLBindings(
        sql.substring(sql.indexOf("\nwhere ") + "\nwhere ".length()),
        bindings.getNullFriendlyBindings());
  }

  private static SQLQuery<Void> query(SQLTemplates templates, boolean literals) {
    var configuration = new Configuration(templates);
    configuration.setUseLiterals(literals);
    return new SQLQuery<>(configuration);
  }
}
