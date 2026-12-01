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

/** Gives every test its own session, in a transaction that is rolled back after the test. */
class ReactiveDatabaseExtension
    implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {

  private Vertx vertx;

  private Mutiny.SessionFactory sessionFactory;

  private VertxBoundSession boundSession;

  private CompletableFuture<Void> rollbackSignal;

  private CompletableFuture<Void> transactionFinished;

  Vertx getVertx() {
    return vertx;
  }

  Mutiny.SessionFactory getSessionFactory() {
    return sessionFactory;
  }

  VertxBoundSession getBoundSession() {
    return boundSession;
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Mode.mode.set("postgresql");
    Mode.target.set(Target.POSTGRESQL);
    vertx = Vertx.vertx();
    var configuration = new Configuration();
    Domain.classes.forEach(configuration::addAnnotatedClass);
    configuration.setProperty(
        AvailableSettings.JAKARTA_JDBC_URL,
        System.getProperty("postgresql.url", "jdbc:postgresql://localhost:5432/querydsl"));
    configuration.setProperty(AvailableSettings.JAKARTA_JDBC_USER, "querydsl");
    configuration.setProperty(AvailableSettings.JAKARTA_JDBC_PASSWORD, "querydsl");
    configuration.setProperty(AvailableSettings.DIALECT, QPostgreSQLDialect.class.getName());
    configuration.setProperty(AvailableSettings.HBM2DDL_AUTO, "create-drop");
    var registry =
        new ReactiveServiceRegistryBuilder()
            .applySettings(configuration.getProperties())
            .addService(VertxInstance.class, () -> vertx)
            .build();
    sessionFactory =
        configuration.buildSessionFactory(registry).unwrap(Mutiny.SessionFactory.class);
  }

  @Override
  public void beforeEach(ExtensionContext extensionContext) {
    var vertxContext = vertx.getOrCreateContext();
    var session = VertxBoundSession.runOnContextAndAwait(vertxContext, sessionFactory::openSession);
    boundSession = new VertxBoundSession(vertxContext, session);
    rollbackSignal = new CompletableFuture<>();
    transactionFinished = new CompletableFuture<>();
    var started = new CompletableFuture<Void>();
    vertxContext.runOnContext(
        ignored ->
            session
                .withTransaction(
                    transaction -> {
                      transaction.markForRollback();
                      started.complete(null);
                      return Uni.createFrom().completionStage(rollbackSignal);
                    })
                .subscribe()
                .with(
                    transactionFinished::complete,
                    failure -> {
                      started.completeExceptionally(failure);
                      transactionFinished.completeExceptionally(failure);
                    }));
    started.join();
  }

  @Override
  public void afterEach(ExtensionContext extensionContext) {
    try {
      boundSession.vertxContext().runOnContext(ignored -> rollbackSignal.complete(null));
      transactionFinished.join();
    } finally {
      boundSession.runOnContextAndAwait(() -> boundSession.session().close());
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
