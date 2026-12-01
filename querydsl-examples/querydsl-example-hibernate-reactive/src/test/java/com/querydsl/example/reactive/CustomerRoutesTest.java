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
package com.querydsl.example.reactive;

import static org.assertj.core.api.Assertions.assertThat;

import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.hibernate.reactive.mutiny.Mutiny;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.PostgreSQL")
class CustomerRoutesTest {

  private static final HttpClient client = HttpClient.newHttpClient();

  private static Vertx vertx;

  private static Mutiny.SessionFactory sessionFactory;

  private static HttpServer server;

  private static List<Customer> seeded;

  @BeforeAll
  static void start() {
    vertx = Vertx.vertx();
    var jdbcUrl = System.getProperty("postgresql.url", "jdbc:postgresql://localhost:5432/querydsl");
    sessionFactory = CustomerApp.sessionFactory(vertx, jdbcUrl, "create-drop");
    seeded =
        List.of(
            new Customer("Ada", "Lovelace", "London"),
            new Customer("Alan", "Turing", "London"),
            new Customer("Grace", "Hopper", "New York"),
            new Customer("Charles", "Babbage", "London"));
    sessionFactory
        .withTransaction(session -> session.persistAll(seeded.toArray()))
        .await()
        .indefinitely();
    server =
        CustomerApp.start(vertx, sessionFactory, 0)
            .toCompletionStage()
            .toCompletableFuture()
            .join();
  }

  @AfterAll
  static void stop() {
    server.close().toCompletionStage().toCompletableFuture().join();
    sessionFactory.close();
    vertx.close().toCompletionStage().toCompletableFuture().join();
  }

  private static HttpResponse<String> send(String method, String path)
      throws IOException, InterruptedException {
    var request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + server.actualPort() + path))
            .method(method, HttpRequest.BodyPublishers.noBody())
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void lists_customers_of_a_city_ordered_by_name() throws Exception {
    var response = send("GET", "/customers?city=London");
    var lastNames =
        new JsonArray(response.body())
            .stream().map(row -> ((JsonObject) row).getString("lastName")).toList();
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(lastNames).containsExactly("Babbage", "Lovelace", "Turing");
  }

  @Test
  void gets_customer_by_id() throws Exception {
    var grace = seeded.get(2);
    var response = send("GET", "/customers/" + grace.getId());
    var json = new JsonObject(response.body());
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(json.getString("firstName")).isEqualTo("Grace");
    assertThat(json.getString("city")).isEqualTo("New York");
    assertThat(send("GET", "/customers/-1").statusCode()).isEqualTo(404);
  }

  @Test
  void lists_names_through_a_constructor_projection() throws Exception {
    var response = send("GET", "/customers/names");
    var names = new JsonArray(response.body());
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(names.getJsonObject(0))
        .isEqualTo(
            new JsonObject()
                .put("id", seeded.get(0).getId())
                .put("firstName", "Ada")
                .put("lastName", "Lovelace"));
    assertThat(names.stream().map(row -> ((JsonObject) row).getString("firstName")).toList())
        .containsExactly("Ada", "Alan", "Grace", "Charles");
  }

  @Test
  void deletes_customer_in_a_transaction() throws Exception {
    var temporary = new Customer("Temporary", "Customer", "Nowhere");
    sessionFactory.withTransaction(session -> session.persist(temporary)).await().indefinitely();
    var path = "/customers/" + temporary.getId();
    assertThat(send("DELETE", path).statusCode()).isEqualTo(204);
    assertThat(send("GET", path).statusCode()).isEqualTo(404);
    assertThat(send("DELETE", path).statusCode()).isEqualTo(404);
  }
}
