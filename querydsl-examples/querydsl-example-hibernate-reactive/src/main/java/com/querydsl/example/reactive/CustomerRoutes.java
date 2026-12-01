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

import com.querydsl.core.types.Projections;
import com.querydsl.jpa.hibernate.reactive.ReactiveHibernateQueryFactory;
import com.querydsl.jpa.hibernate.reactive.ReactiveSessionProvider;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import java.util.List;
import java.util.function.Function;
import org.hibernate.reactive.mutiny.Mutiny;

public final class CustomerRoutes {

  private static final QCustomer customer = QCustomer.customer;

  private final Mutiny.SessionFactory sessionFactory;

  private final ReactiveHibernateQueryFactory queryFactory;

  public CustomerRoutes(Mutiny.SessionFactory sessionFactory) {
    this.sessionFactory = sessionFactory;
    this.queryFactory =
        new ReactiveHibernateQueryFactory(ReactiveSessionProvider.ofSessionFactory(sessionFactory));
  }

  public Router router(Vertx vertx) {
    var router = Router.router(vertx);
    router.get("/customers").handler(this::listCustomers);
    router.get("/customers/names").handler(this::listNames);
    router.get("/customers/:id").handler(this::getCustomer);
    router.delete("/customers/:id").handler(this::deleteCustomer);
    return router;
  }

  private void listCustomers(RoutingContext context) {
    var query =
        queryFactory
            .selectFrom(customer)
            .orderBy(customer.lastName.asc(), customer.firstName.asc());
    var city = context.queryParams().get("city");
    if (city != null) {
      query.where(customer.city.eq(city));
    }
    respond(context, query.list().map(customers -> toJson(customers, CustomerRoutes::toJson)));
  }

  private void listNames(RoutingContext context) {
    var names =
        queryFactory
            .select(
                Projections.constructor(
                    CustomerName.class, customer.id, customer.firstName, customer.lastName))
            .from(customer)
            .orderBy(customer.id.asc())
            .list();
    respond(context, names.map(rows -> toJson(rows, CustomerRoutes::toJson)));
  }

  private void getCustomer(RoutingContext context) {
    var id = Long.valueOf(context.pathParam("id"));
    var found = queryFactory.selectFrom(customer).where(customer.id.eq(id)).one();
    respond(context, found.map(row -> row == null ? null : toJson(row)));
  }

  private void deleteCustomer(RoutingContext context) {
    var id = Long.valueOf(context.pathParam("id"));
    sessionFactory
        .withTransaction(
            session -> queryFactory.delete(customer).where(customer.id.eq(id)).executeAsUni())
        .subscribe()
        .with(
            deleted -> context.response().setStatusCode(deleted == 0 ? 404 : 204).end(),
            context::fail);
  }

  private static void respond(RoutingContext context, Uni<?> json) {
    json.subscribe()
        .with(
            body -> {
              if (body == null) {
                context.response().setStatusCode(404).end();
              } else {
                context
                    .response()
                    .putHeader("content-type", "application/json")
                    .end(body.toString());
              }
            },
            context::fail);
  }

  private static <T> JsonArray toJson(List<T> rows, Function<T, JsonObject> mapper) {
    var array = new JsonArray();
    rows.forEach(row -> array.add(mapper.apply(row)));
    return array;
  }

  private static JsonObject toJson(Customer row) {
    return new JsonObject()
        .put("id", row.getId())
        .put("firstName", row.getFirstName())
        .put("lastName", row.getLastName())
        .put("city", row.getCity());
  }

  private static JsonObject toJson(CustomerName row) {
    return new JsonObject()
        .put("id", row.id())
        .put("firstName", row.firstName())
        .put("lastName", row.lastName());
  }
}
