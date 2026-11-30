/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.fulltext;

import static fluentq.sql.fulltext.FullTextDialects.buildWithOnlyFullTextExtension;
import static fluentq.sql.fulltext.FullTextDialects.buildWithoutExtensions;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import fluentq.core.types.Expression;
import fluentq.core.types.Predicate;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.Configuration;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.RelationalPathBase;
import fluentq.sql.SQLBindings;
import fluentq.sql.SQLQuery;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplates;
import fluentq.sql.SQLiteTemplates;
import fluentq.sql.SingleStoreTemplates;
import org.junit.jupiter.api.Test;

class FullTextSerializationTest {

  private static final QArticle article = new QArticle("a");

  @Test
  void rendersPostgreSQLSearchesOnTsVectorPaths() {
    SQLTemplates templates = FullTextDialects.buildPostgreSQLFullTextTemplates();
    var vector = article.searchVector;

    assertThat(whereSql(templates, vector.query("fox & dog")))
        .isEqualTo("a.search_vector @@ to_tsquery(?)");
    assertThat(whereSql(templates, vector.query("pg_catalog.simple", "fox")))
        .isEqualTo("a.search_vector @@ to_tsquery('pg_catalog.simple'::regconfig, ?)");
    assertThat(whereSql(templates, vector.plain("fox")))
        .isEqualTo("a.search_vector @@ plainto_tsquery(?)");
    assertThat(whereSql(templates, vector.plain("english", "fox")))
        .isEqualTo("a.search_vector @@ plainto_tsquery('english'::regconfig, ?)");
    assertThat(whereSql(templates, vector.phrase("fox")))
        .isEqualTo("a.search_vector @@ phraseto_tsquery(?)");
    assertThat(whereSql(templates, vector.phrase("english", "fox")))
        .isEqualTo("a.search_vector @@ phraseto_tsquery('english'::regconfig, ?)");
    assertThat(whereSql(templates, vector.websearch("fox")))
        .isEqualTo("a.search_vector @@ websearch_to_tsquery(?)");
    assertThat(whereSql(templates, vector.websearch("english", "fox")))
        .isEqualTo("a.search_vector @@ websearch_to_tsquery('english'::regconfig, ?)");
  }

  @Test
  void rendersPostgreSQLToTsVectorRankAndHeadline() {
    SQLTemplates templates = FullTextDialects.buildPostgreSQLFullTextTemplates();
    var query = article.searchVector.websearchToTsQuery("english", "fox");

    assertThat(selectSql(templates, new ToTsVector(article.body))).isEqualTo("to_tsvector(a.body)");
    assertThat(selectSql(templates, article.bodyVector))
        .isEqualTo("to_tsvector('english'::regconfig, a.body)");
    assertThat(whereSql(templates, article.bodyVector.plain("english", "fox")))
        .isEqualTo(
            "to_tsvector('english'::regconfig, a.body) @@ plainto_tsquery('english'::regconfig, ?)");
    assertThat(selectSql(templates, article.searchVector.rank(query)))
        .isEqualTo("ts_rank(a.search_vector, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, article.searchVector.rank(query, 32)))
        .isEqualTo("ts_rank(a.search_vector, websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(selectSql(templates, article.searchVector.rankCd(query)))
        .isEqualTo("ts_rank_cd(a.search_vector, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, article.searchVector.rankCd(query, 1)))
        .isEqualTo("ts_rank_cd(a.search_vector, websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(selectSql(templates, query.headline(article.body)))
        .isEqualTo("ts_headline(a.body, websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, query.headline("english", article.body)))
        .isEqualTo(
            "ts_headline('english'::regconfig, a.body,"
                + " websearch_to_tsquery('english'::regconfig, ?))");
    assertThat(selectSql(templates, query.headline("english", article.body, "MaxWords=5")))
        .isEqualTo(
            "ts_headline('english'::regconfig, a.body,"
                + " websearch_to_tsquery('english'::regconfig, ?), ?)");
    assertThat(TsVectorType.DEFAULT.getLiteral(new TsVector("'it''s':1 'fox':2")))
        .isEqualTo("'''it''''s'':1 ''fox'':2'::tsvector");
  }

  @Test
  void rejectsTextSearchConfigurationsThatAreNotPlainNames() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new ToTsVector("english'::regconfig, body) --", article.body))
        .withMessageContaining("Invalid text search configuration name");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> article.searchVector.websearch("", "fox"));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> article.searchVector.plain("a.b.c", "fox"));
  }

  @Test
  void rendersMySQLFullTextIndexSearches() {
    SQLTemplates templates = FullTextDialects.buildMySQLFullTextTemplates();

    assertThat(whereSql(templates, article.ftBody.inNaturalLanguageMode("fox")))
        .isEqualTo("match(a.body) against (? in natural language mode)");
    assertThat(whereSql(templates, article.ftTitleBody.inBooleanMode("+fox -dog")))
        .isEqualTo("match(a.title, a.body) against (? in boolean mode)");
    assertThat(whereSql(templates, article.ftTitleBody.withQueryExpansion("fox")))
        .isEqualTo("match(a.title, a.body) against (? with query expansion)");
    assertThat(selectSql(templates, article.ftTitleBody.inBooleanMode("fox").relevance()))
        .isEqualTo("match(a.title, a.body) against (? in boolean mode)");
    assertThat(
            selectSql(
                FullTextDialects.buildMariaDBFullTextTemplates(), article.ftBody.relevance("fox")))
        .isEqualTo("match(a.body) against (? in natural language mode)");
  }

  @Test
  void rendersSQLServerColumnAndIndexPredicates() {
    SQLTemplates templates = FullTextDialects.buildSQLServerFullTextTemplates();

    assertThat(whereSql(templates, article.body.contains("\"fox*\"")))
        .isEqualTo("contains(a.body, ?)");
    assertThat(whereSql(templates, article.body.freetext("quick fox")))
        .isEqualTo("freetext((a.body), ?)");
    assertThat(whereSql(templates, article.fullTextIndex.contains("fox")))
        .isEqualTo("contains((a.title, a.body), ?)");
    assertThat(whereSql(templates, article.fullTextIndex.freetext("quick fox")))
        .isEqualTo("freetext((a.title, a.body), ?)");
  }

  @Test
  void rendersSQLServerFullTextTables() {
    var containsTable = article.fullTextIndex.containsTable("fox", "ft");
    var bindings =
        new SQLQuery<Void>(new Configuration(FullTextDialects.buildSQLServerFullTextTemplates()))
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
            inner join containstable([fulltext_article], ([title], [body]), ?) as ft
            on ft."KEY" = a.id
            order by ft.RANK desc\
            """);
    assertThat(bindings.getNullFriendlyBindings()).containsExactly("fox");

    var oddTable = new RelationalPathBase<>(Object.class, "b", "dbo", "odd]name");
    var freetextTable =
        new SQLServerFullTextIndex(oddTable, article.body).freetextTable("fox", "ft");
    assertThat(
            new SQLQuery<Void>(
                    new Configuration(FullTextDialects.buildSQLServerFullTextTemplates()))
                .select(freetextTable.rank())
                .from(article)
                .join(freetextTable.function(), freetextTable.alias())
                .getSQL()
                .getSQL())
        .isEqualTo(
            """
            select ft.RANK
            from fulltext_article a
            join freetexttable([dbo].[odd]]name], ([body]), ?) as ft\
            """);
  }

  @Test
  void rendersSQLiteFts5Functions() {
    SQLTemplates templates = FullTextDialects.buildSQLiteFullTextTemplates();

    assertThat(whereSql(templates, article.fts5.match("fox OR dog")))
        .isEqualTo("a.fulltext_article match ?");
    assertThat(whereSql(templates, article.body.contains("fox"))).isEqualTo("a.body match ?");
    assertThat(selectSql(templates, article.fts5.bm25())).isEqualTo("bm25(a.fulltext_article)");
    assertThat(
            query(templates, false)
                .select(article.fts5.highlight(article.body, "<b>", "</b>"))
                .from(article)
                .getSQL()
                .getNullFriendlyBindings())
        .containsExactly(2, "<b>", "</b>");
    assertThat(selectSql(templates, article.fts5.snippet(article.title, "<b>", "</b>", "...", 8)))
        .isEqualTo("snippet(a.fulltext_article, ?, ?, ?, ?, ?)");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> article.fts5.highlight(new QArticle("other").body, "<b>", "</b>"));
  }

  @Test
  void failsClearlyOnDialectsWithoutTheFunction() {
    var postgresMatch = article.bodyVector.plain("fox");
    var mysqlMatch = article.ftBody.inBooleanMode("fox");
    var columnContains = article.body.contains("fox");

    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(FullTextDialects.buildMySQLFullTextTemplates(), postgresMatch))
        .withMessageContaining("No pattern found for TS_MATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> whereSql(buildWithoutExtensions(PostgreSQLTemplates.builder()), postgresMatch))
        .withMessageContaining("No pattern found for TS_MATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(
                    buildWithOnlyFullTextExtension(CockroachDBTemplates.builder()), postgresMatch))
        .withMessageContaining("No pattern found for TS_MATCH");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(FullTextDialects.buildPostgreSQLFullTextTemplates(), mysqlMatch))
        .withMessageContaining("No pattern found for MATCH_AGAINST_BOOLEAN");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(buildWithoutExtensions(MySQLTemplates.builder()), mysqlMatch))
        .withMessageContaining("No pattern found for MATCH_AGAINST_BOOLEAN");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(
                    buildWithOnlyFullTextExtension(SingleStoreTemplates.builder()), mysqlMatch))
        .withMessageContaining("No pattern found for MATCH_AGAINST_BOOLEAN");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(buildWithoutExtensions(SQLServer2012Templates.builder()), columnContains))
        .withMessageContaining("No pattern found for FULLTEXT_CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> whereSql(buildWithoutExtensions(SQLiteTemplates.builder()), columnContains))
        .withMessageContaining("No pattern found for FULLTEXT_CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> whereSql(FullTextDialects.buildMySQLFullTextTemplates(), columnContains))
        .withMessageContaining("No pattern found for FULLTEXT_CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(
                    FullTextDialects.buildSQLiteFullTextTemplates(),
                    article.fullTextIndex.contains("x")))
        .withMessageContaining("No pattern found for CONTAINS");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(
                    FullTextDialects.buildSQLiteFullTextTemplates(), article.body.freetext("x")))
        .withMessageContaining("No pattern found for FREETEXT");
    assertThatIllegalArgumentException()
        .isThrownBy(
            () ->
                whereSql(
                    FullTextDialects.buildPostgreSQLFullTextTemplates(), article.fts5.match("x")))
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
