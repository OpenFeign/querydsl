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

import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpServer;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;
import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.reactive.mutiny.Mutiny;
import org.hibernate.reactive.provider.ReactiveServiceRegistryBuilder;
import org.hibernate.reactive.vertx.VertxInstance;

public final class CustomerApp {

  private CustomerApp() {}

  public static Mutiny.SessionFactory sessionFactory(
      Vertx vertx, String jdbcUrl, String schemaAction) {
    var configuration = new Configuration().addAnnotatedClass(Customer.class);
    configuration.setProperty(AvailableSettings.JAKARTA_JDBC_URL, jdbcUrl);
    configuration.setProperty(AvailableSettings.JAKARTA_JDBC_USER, "querydsl");
    configuration.setProperty(AvailableSettings.JAKARTA_JDBC_PASSWORD, "querydsl");
    configuration.setProperty(AvailableSettings.DIALECT, PostgreSQLDialect.class.getName());
    configuration.setProperty(AvailableSettings.HBM2DDL_AUTO, schemaAction);
    var registry =
        new ReactiveServiceRegistryBuilder()
            .applySettings(configuration.getProperties())
            .addService(VertxInstance.class, () -> vertx)
            .build();
    return configuration.buildSessionFactory(registry).unwrap(Mutiny.SessionFactory.class);
  }

  public static Future<HttpServer> start(
      Vertx vertx, Mutiny.SessionFactory sessionFactory, int port) {
    return vertx
        .createHttpServer()
        .requestHandler(new CustomerRoutes(sessionFactory).router(vertx))
        .listen(port);
  }

  public static void main(String[] args) {
    var vertx = Vertx.vertx();
    var jdbcUrl = System.getProperty("postgresql.url", "jdbc:postgresql://localhost:5432/querydsl");
    start(vertx, sessionFactory(vertx, jdbcUrl, "update"), 8080);
  }
}
