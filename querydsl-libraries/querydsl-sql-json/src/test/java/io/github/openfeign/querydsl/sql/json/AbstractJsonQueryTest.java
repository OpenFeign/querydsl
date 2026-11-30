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
package io.github.openfeign.querydsl.sql.json;

import static io.github.openfeign.querydsl.sql.json.JsonExpressions.jsonArray;
import static io.github.openfeign.querydsl.sql.json.JsonExpressions.jsonArrayAgg;
import static io.github.openfeign.querydsl.sql.json.JsonExpressions.jsonObject;
import static io.github.openfeign.querydsl.sql.json.JsonExpressions.jsonObjectAgg;
import static io.github.openfeign.querydsl.sql.json.JsonExpressions.jsonTable;
import static io.github.openfeign.querydsl.sql.json.QJsonDocument.jsonDocument;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLQueryFactory;
import com.querydsl.sql.SQLTemplates;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class AbstractJsonQueryTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String ALICE =
      """
      {"name": "Alice", "age": 30, "tags": ["admin", "dev"],
       "address": {"city": "Lisbon", "zip": "1000"},
       "items": [{"sku": "A1", "qty": 2, "price": 1.5, "gift": true},
                 {"sku": "B2", "qty": 1, "price": 10.25, "gift": false}]}""";

  private static final String BOB =
      """
      {"name": "Bob", "age": 25, "tags": ["dev"], "address": {"city": "Porto"},
       "items": [{"sku": "C3", "qty": 5, "price": 2, "gift": false}]}""";

  private static final String CAROL =
      """
      {"name": "Carol", "tags": [], "items": []}""";

  private Connection connection;

  private SQLQueryFactory queryFactory;

  protected abstract Connection connect() throws SQLException;

  protected abstract SQLTemplates createTemplates();

  protected abstract void recreateJsonDocumentTable(Connection connection) throws SQLException;

  protected Set<JsonOps> unsupportedOperators() {
    return EnumSet.noneOf(JsonOps.class);
  }

  protected static String url(String database, String defaultUrl) {
    return System.getProperty("querydsl.json." + database + ".url", defaultUrl);
  }

  protected static void recreateTable(Connection connection, String idType, String jsonType)
      throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.execute("drop table if exists json_document");
      statement.execute(
          "create table json_document (id %s primary key, title varchar(100), data %s)"
              .formatted(idType, jsonType));
    }
  }

  @BeforeAll
  void connectCreateTableAndInsertSampleDocuments() throws Exception {
    connection = connect();
    recreateJsonDocumentTable(connection);
    queryFactory = new SQLQueryFactory(new Configuration(createTemplates()), () -> connection);
    queryFactory
        .insert(jsonDocument)
        .columns(jsonDocument.id, jsonDocument.title, jsonDocument.data)
        .values(1L, "first", MAPPER.readTree(ALICE))
        .addBatch()
        .values(2L, "second", MAPPER.readTree(BOB))
        .addBatch()
        .values(3L, "third", MAPPER.readTree(CAROL))
        .addBatch()
        .execute();
  }

  @AfterAll
  void dropJsonDocumentTableAndCloseConnection() throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.execute("drop table json_document");
    }
    connection.close();
  }

  @Test
  void selectDocumentReturnsInsertedJson() throws Exception {
    var data =
        queryFactory
            .select(jsonDocument.data)
            .from(jsonDocument)
            .where(jsonDocument.id.eq(2L))
            .fetchOne();

    assertThat(data).isEqualTo(MAPPER.readTree(BOB));
  }

  @Test
  void getTextByKey() {
    assumeSupported(JsonOps.GET_KEY_TEXT);
    assertThat(fetchOrderedById(jsonDocument.data.getText("name")))
        .containsExactly("Alice", "Bob", "Carol");
  }

  @Test
  void getTextByIndex() {
    assumeSupported(JsonOps.GET_INDEX_TEXT);
    assertThat(fetchOrderedById(jsonDocument.data.get("tags").getText(0)))
        .containsExactly("admin", "dev", null);
  }

  @Test
  void pathText() {
    assumeSupported(JsonOps.GET_PATH_TEXT);
    assertThat(fetchOrderedById(jsonDocument.data.pathText("$.address.city")))
        .containsExactly("Lisbon", "Porto", null);
  }

  @Test
  void filterByText() {
    assumeSupported(JsonOps.GET_KEY_TEXT);
    var ids =
        queryFactory
            .select(jsonDocument.id)
            .from(jsonDocument)
            .where(jsonDocument.data.getText("name").eq("Bob"))
            .fetch();

    assertThat(ids).containsExactly(2L);
  }

  @Test
  void getObjectByKey() throws Exception {
    assumeSupported(JsonOps.GET_KEY);
    assertThat(fetchFirstDocument(jsonDocument.data.get("address")))
        .isEqualTo(MAPPER.readTree("{\"city\": \"Lisbon\", \"zip\": \"1000\"}"));
  }

  @Test
  void getObjectByIndex() throws Exception {
    assumeSupported(JsonOps.GET_INDEX);
    assertThat(fetchFirstDocument(jsonDocument.data.get("items").get(1)))
        .isEqualTo(
            MAPPER.readTree("{\"sku\": \"B2\", \"qty\": 1, \"price\": 10.25, \"gift\": false}"));
  }

  @Test
  void getArrayByPath() throws Exception {
    assumeSupported(JsonOps.GET_PATH);
    assertThat(fetchFirstDocument(jsonDocument.data.path("$.tags")))
        .isEqualTo(MAPPER.readTree("[\"admin\", \"dev\"]"));
  }

  @Test
  void contains() {
    assumeSupported(JsonOps.CONTAINS);
    assertThat(fetchIdsWhere(jsonDocument.data.contains("{\"tags\": [\"admin\"]}")))
        .containsExactly(1L);
    assertThat(fetchIdsWhere(jsonDocument.data.contains("{\"tags\": [\"dev\"]}")))
        .containsExactly(1L, 2L);
  }

  @Test
  void hasKey() {
    assumeSupported(JsonOps.HAS_KEY);
    assertThat(fetchIdsWhere(jsonDocument.data.hasKey("age"))).containsExactly(1L, 2L);
  }

  @Test
  void hasPath() {
    assumeSupported(JsonOps.HAS_PATH);
    assertThat(fetchIdsWhere(jsonDocument.data.hasPath("$.address.zip"))).containsExactly(1L);
  }

  @Test
  void buildObject() throws Exception {
    assumeSupported(JsonOps.OBJECT);
    var object = jsonObject().put("id", jsonDocument.id).put("title", jsonDocument.title).build();

    assertThat(fetchFirstDocument(object))
        .isEqualTo(MAPPER.readTree("{\"id\": 1, \"title\": \"first\"}"));
  }

  @Test
  void buildArray() throws Exception {
    assumeSupported(JsonOps.ARRAY);
    assertThat(fetchFirstDocument(jsonArray(jsonDocument.id, jsonDocument.title)))
        .isEqualTo(MAPPER.readTree("[1, \"first\"]"));
  }

  @Test
  void aggregateArray() {
    assumeSupported(JsonOps.ARRAY_AGG);
    var titles =
        queryFactory.select(jsonArrayAgg(jsonDocument.title)).from(jsonDocument).fetchOne();

    List<String> elements = new ArrayList<>();
    titles.forEach(element -> elements.add(element.asText()));
    assertThat(elements).containsExactlyInAnyOrder("first", "second", "third");
  }

  @Test
  void aggregateObject() throws Exception {
    assumeSupported(JsonOps.OBJECT_AGG);
    var idsByTitle =
        queryFactory
            .select(jsonObjectAgg(jsonDocument.title, jsonDocument.id))
            .from(jsonDocument)
            .fetchOne();

    assertThat(idsByTitle)
        .isEqualTo(MAPPER.readTree("{\"first\": 1, \"second\": 2, \"third\": 3}"));
  }

  @Test
  void jsonTableOverColumn() {
    assumeSupported(JsonOps.TABLE);
    var items =
        jsonTable(jsonDocument.data, "$.items", "item")
            .column("sku", String.class, "$.sku")
            .column("qty", Integer.class, "$.qty")
            .column("total", Long.class, "$.qty")
            .column("price", Double.class, "$.price")
            .column("amount", BigDecimal.class, "$.price")
            .column("gift", Boolean.class, "$.gift");
    var sku = items.getString("sku");
    var query =
        queryFactory
            .select(
                jsonDocument.id,
                sku,
                items.getNumber("qty", Integer.class),
                items.getNumber("total", Long.class),
                items.getNumber("price", Double.class),
                items.getNumber("amount", BigDecimal.class),
                items.getBoolean("gift"))
            .from(jsonDocument);
    var rows =
        items.addTo(query).orderBy(jsonDocument.id.asc(), sku.asc()).fetch().stream()
            .map(
                row ->
                    row.get(0, Long.class)
                        + "|"
                        + row.get(1, String.class)
                        + "|"
                        + row.get(2, Integer.class)
                        + "|"
                        + row.get(3, Long.class)
                        + "|"
                        + row.get(4, Double.class)
                        + "|"
                        + row.get(5, BigDecimal.class).stripTrailingZeros().toPlainString()
                        + "|"
                        + row.get(6, Boolean.class))
            .toList();

    assertThat(rows)
        .containsExactly(
            "1|A1|2|2|1.5|1.5|true", "1|B2|1|1|10.25|10.25|false", "2|C3|5|5|2.0|2|false");
  }

  @Test
  void jsonTableOverParameter() {
    assumeSupported(JsonOps.TABLE);
    var numbers =
        jsonTable(Expressions.constant("[{\"n\": 3}, {\"n\": 1}, {\"n\": 2}]"), "$", "numbers")
            .column("n", Integer.class, "$.n");
    var n = numbers.getNumber("n", Integer.class);

    assertThat(queryFactory.select(n).from(numbers).orderBy(n.asc()).fetch())
        .containsExactly(1, 2, 3);
  }

  private List<String> fetchOrderedById(Expression<String> expression) {
    return queryFactory
        .select(expression)
        .from(jsonDocument)
        .orderBy(jsonDocument.id.asc())
        .fetch();
  }

  private JsonNode fetchFirstDocument(JsonExpression expression) {
    return queryFactory
        .select(expression)
        .from(jsonDocument)
        .where(jsonDocument.id.eq(1L))
        .fetchOne();
  }

  private List<Long> fetchIdsWhere(Predicate predicate) {
    return queryFactory
        .select(jsonDocument.id)
        .from(jsonDocument)
        .where(predicate)
        .orderBy(jsonDocument.id.asc())
        .fetch();
  }

  private void assumeSupported(JsonOps operator) {
    assumeFalse(
        unsupportedOperators().contains(operator), () -> operator + " is not supported here");
  }
}
