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
package com.querydsl.jpa.hibernate.reactive;

import com.querydsl.core.Target;
import com.querydsl.jpa.Mode;
import com.querydsl.jpa.domain.Domain;
import com.querydsl.jpa.support.QPostgreSQLDialect;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import java.util.concurrent.CompletableFuture;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.cfg.Configuration;
import org.hibernate.reactive.mutiny.Mutiny;
import org.hibernate.reactive.provider.ReactiveServiceRegistryBuilder;
import org.hibernate.reactive.vertx.VertxInstance;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Builds a reactive session factory for the PostgreSQL test database once per test class, and gives
 * every test its own session with a transaction that is rolled back afterwards, so a failing
 * statement cannot abort the transaction of the next test.
 */
class ReactiveDatabaseExtension
    implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

  private Vertx vertx;

  private Mutiny.SessionFactory sessionFactory;

  private ReactiveSessionContext context;

  private CompletableFuture<Void> rollback;

  private CompletableFuture<Void> finished;

  Mutiny.SessionFactory sessionFactory() {
    return sessionFactory;
  }

  ReactiveSessionContext context() {
    return context;
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Mode.mode.set("postgresql");
    Mode.target.set(Target.POSTGRESQL);
    vertx = Vertx.vertx();
    var cfg = new Configuration();
    Domain.classes.forEach(cfg::addAnnotatedClass);
    cfg.setProperty(
        AvailableSettings.JAKARTA_JDBC_URL,
        System.getProperty("postgresql.url", "jdbc:postgresql://localhost:5432/querydsl"));
    cfg.setProperty(AvailableSettings.JAKARTA_JDBC_USER, "querydsl");
    cfg.setProperty(AvailableSettings.JAKARTA_JDBC_PASSWORD, "querydsl");
    cfg.setProperty(AvailableSettings.DIALECT, QPostgreSQLDialect.class.getName());
    cfg.setProperty(AvailableSettings.HBM2DDL_AUTO, "create-drop");
    var registry =
        new ReactiveServiceRegistryBuilder()
            .applySettings(cfg.getProperties())
            .addService(VertxInstance.class, () -> vertx)
            .build();
    sessionFactory = cfg.buildSessionFactory(registry).unwrap(Mutiny.SessionFactory.class);
  }

  @Override
  public void beforeEach(ExtensionContext extensionContext) {
    var vertxContext = vertx.getOrCreateContext();
    var session = ReactiveSessionContext.block(vertxContext, sessionFactory::openSession);
    context = new ReactiveSessionContext(vertxContext, session);
    rollback = new CompletableFuture<>();
    finished = new CompletableFuture<>();
    var started = new CompletableFuture<Void>();
    vertxContext.runOnContext(
        ignored ->
            session
                .withTransaction(
                    transaction -> {
                      transaction.markForRollback();
                      started.complete(null);
                      return Uni.createFrom().completionStage(rollback);
                    })
                .subscribe()
                .with(
                    finished::complete,
                    failure -> {
                      started.completeExceptionally(failure);
                      finished.completeExceptionally(failure);
                    }));
    started.join();
  }

  @Override
  public void afterEach(ExtensionContext extensionContext) {
    try {
      context.context().runOnContext(ignored -> rollback.complete(null));
      finished.join();
    } finally {
      context.block(() -> context.session().close());
    }
  }

  @Override
  public void afterAll(ExtensionContext extensionContext) {
    try {
      sessionFactory.close();
      vertx.close().toCompletionStage().toCompletableFuture().join();
    } finally {
      Mode.mode.remove();
      Mode.target.remove();
    }
  }
}
