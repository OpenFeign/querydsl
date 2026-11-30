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
package fluentq.sql.json;

import static fluentq.sql.json.JsonDialects.buildWithOnlyJsonExtension;
import static fluentq.sql.json.JsonExpressions.jsonArray;
import static fluentq.sql.json.JsonExpressions.jsonArrayAgg;
import static fluentq.sql.json.JsonExpressions.jsonObject;
import static fluentq.sql.json.JsonExpressions.jsonObjectAgg;
import static fluentq.sql.json.JsonExpressions.jsonTable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import fluentq.core.types.Expression;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.Configuration;
import fluentq.sql.H2Templates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLQuery;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplates;
import fluentq.sql.SQLiteTemplates;
import fluentq.sql.SingleStoreTemplates;
import fluentq.sql.json.types.JsonNodeType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonTemplatesTest {

  private static final QJsonDocument d = new QJsonDocument("d");

  private static final List<Expression<?>> NAVIGATION =
      List.of(
          d.data.get("name"),
          d.data.get(0),
          d.data.path("$.a.b"),
          d.data.getText("name"),
          d.data.getText(1),
          d.data.pathText("$.a[0]"),
          d.data.hasKey("name"),
          d.data.hasPath("$.a"));

  private static final List<Expression<?>> BUILDERS =
      List.of(
          jsonObject().put("id", d.id).put("title", d.title).build(),
          jsonArray(d.id, d.title),
          jsonArrayAgg(d.title),
          jsonObjectAgg(d.title, d.id));

  @Test
  void postgreSQL() {
    SQLTemplates templates = buildWithOnlyJsonExtension(PostgreSQLTemplates.builder());
    assertThat(renderAll(templates, NAVIGATION))
        .containsExactly(
            "(d.data -> ?)",
            "(d.data -> ?)",
            "jsonb_path_query_first(cast(d.data as jsonb), '$.a.b')",
            "(d.data ->> ?)",
            "(d.data ->> ?)",
            "(jsonb_path_query_first(cast(d.data as jsonb), '$.a[0]') #>> '{}')",
            "(cast(d.data as jsonb) ?? ?)",
            "jsonb_path_exists(cast(d.data as jsonb), '$.a')");
    assertThat(render(templates, d.data.contains("{\"a\":1}")))
        .isEqualTo("(cast(d.data as jsonb) @> cast(? as jsonb))");
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "jsonb_build_object(?, d.id, ?, d.title)",
            "jsonb_build_array(d.id, d.title)",
            "jsonb_agg(d.title)",
            "jsonb_object_agg(d.title, d.id)");
    assertThat(renderJsonTable(templates))
        .isEqualTo(
            "from json_document d, lateral (select (jsonb_path_query_first(jt_row.v, '$.sku') #>>"
                + " '{}') as sku, cast(jsonb_path_query_first(jt_row.v, '$.qty') #>> '{}' as"
                + " integer) as qty, cast(jsonb_path_query_first(jt_row.v, '$.price') #>> '{}' as"
                + " numeric) as price from jsonb_path_query(cast(d.data as jsonb), '$.items[*]') as"
                + " jt_row(v)) as item");
  }

  @Test
  void mySQL() {
    assertMySQLFamily(buildWithOnlyJsonExtension(MySQLTemplates.builder()));
  }

  @Test
  void mariaDB() {
    assertMySQLFamily(buildWithOnlyJsonExtension(MariaDBTemplates.builder()));
  }

  @Test
  void oracle() {
    SQLTemplates templates = buildWithOnlyJsonExtension(OracleTemplates.builder());
    assertThat(renderAll(templates, NAVIGATION))
        .containsExactly(
            "json_query(d.data, '$.\"name\"')",
            "json_query(d.data, '$[0]')",
            "json_query(d.data, '$.a.b')",
            "json_value(d.data, '$.\"name\"')",
            "json_value(d.data, '$[1]')",
            "json_value(d.data, '$.a[0]')",
            "json_exists(d.data, '$.\"name\"')",
            "json_exists(d.data, '$.a')");
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "json_object(? value d.id, ? value d.title)",
            "json_array(d.id, d.title)",
            "json_arrayagg(d.title)",
            "json_objectagg(d.title value d.id)");
    assertThat(renderJsonTable(templates))
        .isEqualTo(
            "from json_document d, json_table(d.data, '$.items[*]' columns (sku varchar2(4000) path"
                + " '$.sku', qty number(10) path '$.qty', price number path '$.price')) item");
    assertUnsupported(templates, d.data.contains("{}"));
  }

  @Test
  void sqlServer() {
    SQLTemplates templates = buildWithOnlyJsonExtension(SQLServer2012Templates.builder());
    assertThat(renderAll(templates, NAVIGATION))
        .containsExactly(
            "json_query(d.data, '$.\"name\"')",
            "json_query(d.data, '$[0]')",
            "json_query(d.data, '$.a.b')",
            "json_value(d.data, '$.\"name\"')",
            "json_value(d.data, '$[1]')",
            "json_value(d.data, '$.a[0]')",
            "(json_path_exists(d.data, '$.\"name\"') = 1)",
            "(json_path_exists(d.data, '$.a') = 1)");
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "json_object(?:d.id, ?:d.title)",
            "json_array(d.id, d.title)",
            "json_arrayagg(d.title)",
            "json_objectagg(d.title:d.id)");
    assertThat(renderJsonTable(templates))
        .isEqualTo(
            "from json_document d\ncross apply openjson(d.data, '$.items') with (sku"
                + " nvarchar(4000) '$.sku', qty int '$.qty', price decimal(38,10) '$.price') as"
                + " item");
    assertUnsupported(templates, d.data.contains("{}"));
  }

  @Test
  void h2() {
    SQLTemplates templates = buildWithOnlyJsonExtension(H2Templates.builder());
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "json_object(? value d.id, ? value d.title)",
            "json_array(d.id, d.title)",
            "json_arrayagg(d.title)",
            "json_objectagg(d.title value d.id)");
    for (Expression<?> navigation : NAVIGATION) {
      assertUnsupported(templates, navigation);
    }
    assertUnsupported(templates, d.data.contains("{}"));
    assertThatThrownBy(() -> renderJsonTable(templates))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("JSON TABLE");
  }

  @Test
  void sqlite() {
    SQLTemplates templates = buildWithOnlyJsonExtension(SQLiteTemplates.builder());
    assertThat(renderAll(templates, NAVIGATION))
        .containsExactly(
            "(d.data -> '$.\"name\"')",
            "(d.data -> '$[0]')",
            "(d.data -> '$.a.b')",
            "(d.data ->> '$.\"name\"')",
            "(d.data ->> '$[1]')",
            "(d.data ->> '$.a[0]')",
            "(json_type(d.data, '$.\"name\"') is not null)",
            "(json_type(d.data, '$.a') is not null)");
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "json_object(?, d.id, ?, d.title)",
            "json_array(d.id, d.title)",
            "json_group_array(d.title)",
            "json_group_object(d.title, d.id)");
    assertUnsupported(templates, d.data.contains("{}"));
    assertThatThrownBy(() -> renderJsonTable(templates))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("JSON TABLE");
  }

  @Test
  void plainDialectWithoutJsonTemplatesFailsClearly() {
    assertUnsupported(
        PostgreSQLTemplates.builder().withoutDiscoveredExtensions().build(),
        d.data.getText("name"));
    assertUnsupported(
        buildWithOnlyJsonExtension(CockroachDBTemplates.builder()), d.data.getText("name"));
    assertUnsupported(
        buildWithOnlyJsonExtension(SingleStoreTemplates.builder()), d.data.getText("name"));
  }

  @Test
  void unsupportedOperationInsidePredicateFailsClearly() {
    assertUnsupported(
        buildWithOnlyJsonExtension(H2Templates.builder()), d.data.getText("name").eq("Bob"));
    assertUnsupported(
        buildWithOnlyJsonExtension(SQLiteTemplates.builder()),
        d.data.contains("{}").and(d.id.gt(1L)));
  }

  @Test
  void wrapsAnyExpressionAsJson() {
    assertThat(
            render(
                buildWithOnlyJsonExtension(PostgreSQLTemplates.builder()),
                JsonExpressions.json(d.title).getText("a")))
        .isEqualTo("(d.title ->> ?)");
    assertThat(JsonExpressions.json(d.data)).isSameAs(d.data);
  }

  @Test
  void nestedJsonOperationsHaveToString() {
    assertThat(jsonArray(d.data.get("a"), d.id).toString()).contains("GET_KEY");
    assertThat(d.data.getText("name").eq("Bob").toString()).contains("GET_KEY_TEXT");
  }

  @Test
  void pathsAreInlinedAsEscapedLiterals() {
    assertThat(
            render(
                buildWithOnlyJsonExtension(MySQLTemplates.builder()),
                d.data.pathText("$.\"it's\"")))
        .isEqualTo("json_unquote(json_extract(d.data, '$.\"it''s\"'))");
    assertThatThrownBy(() -> d.data.path("$.a\\b")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> d.data.path("a")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> d.data.get("a\"b")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> d.data.get(-1)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void jsonTableRejectsUnknownColumnsAndTypes() {
    var items = jsonTable(d.data, "$.items", "item").column("sku", String.class, "$.sku");
    assertThatThrownBy(() -> items.getString("qty")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> items.getNumber("sku", Integer.class))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> items.column("tags", List.class, "$.tags"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> items.column("sku", String.class, "$.sku"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> jsonTable(d.data, "$.items", "bad alias"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void jsonNodeLiterals() throws Exception {
    var node = new ObjectMapper().readTree("{\"a\":\"it's\"}");
    assertThat(JsonNodeType.DEFAULT.getLiteral(node)).isEqualTo("{\"a\":\"it's\"}");
    assertThat(JsonNodeType.POSTGRESQL.getLiteral(node)).isEqualTo("'{\"a\":\"it''s\"}'");
    assertThat(JsonNodeType.H2.getLiteral(node)).isEqualTo("JSON '{\"a\":\"it''s\"}'");
  }

  private static void assertMySQLFamily(SQLTemplates templates) {
    assertThat(renderAll(templates, NAVIGATION))
        .containsExactly(
            "json_extract(d.data, '$.\"name\"')",
            "json_extract(d.data, '$[0]')",
            "json_extract(d.data, '$.a.b')",
            "json_unquote(json_extract(d.data, '$.\"name\"'))",
            "json_unquote(json_extract(d.data, '$[1]'))",
            "json_unquote(json_extract(d.data, '$.a[0]'))",
            "json_contains_path(d.data, 'one', '$.\"name\"')",
            "json_contains_path(d.data, 'one', '$.a')");
    assertThat(render(templates, d.data.contains("{\"a\":1}")))
        .isEqualTo("json_contains(d.data, ?)");
    assertThat(renderAll(templates, BUILDERS))
        .containsExactly(
            "json_object(?, d.id, ?, d.title)",
            "json_array(d.id, d.title)",
            "json_arrayagg(d.title)",
            "json_objectagg(d.title, d.id)");
    assertThat(renderJsonTable(templates))
        .isEqualTo(
            "from json_document d, json_table(d.data, '$.items[*]' columns (sku varchar(4000) path"
                + " '$.sku', qty int path '$.qty', price decimal(38,10) path '$.price')) as item");
  }

  private static void assertUnsupported(SQLTemplates templates, Expression<?> expression) {
    assertThatThrownBy(() -> render(templates, expression))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No pattern found for JSON ");
  }

  private static List<String> renderAll(SQLTemplates templates, List<Expression<?>> expressions) {
    return expressions.stream().map(expression -> render(templates, expression)).toList();
  }

  private static String render(SQLTemplates templates, Expression<?> expression) {
    var sql =
        new SQLQuery<Void>(new Configuration(templates))
            .select(expression)
            .from(d)
            .getSQL()
            .getSQL();
    return sql.substring("select ".length(), sql.indexOf("\nfrom"));
  }

  private static String renderJsonTable(SQLTemplates templates) {
    var items =
        jsonTable(d.data, "$.items", "item")
            .column("sku", String.class, "$.sku")
            .column("qty", Integer.class, "$.qty")
            .column("price", BigDecimal.class, "$.price");
    var query = new SQLQuery<Void>(new Configuration(templates)).select(d.id).from(d);
    var sql = items.addTo(query).getSQL().getSQL();
    return sql.substring(sql.indexOf("from "));
  }
}
