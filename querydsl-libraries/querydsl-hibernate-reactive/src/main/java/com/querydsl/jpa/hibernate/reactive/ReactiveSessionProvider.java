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

import io.smallrye.mutiny.Uni;
import java.util.function.Function;
import java.util.function.Supplier;
import org.hibernate.reactive.mutiny.Mutiny;

/**
 * Gives queries and clauses access to a reactive session. Transactions are never opened here, so
 * the work composes with an enclosing {@code withTransaction}.
 */
public interface ReactiveSessionProvider {

  <R> Uni<R> withSession(Function<Mutiny.Session, Uni<R>> work);

  static ReactiveSessionProvider ofSession(Mutiny.Session session) {
    return ofSessionSupplier(() -> session);
  }

  static ReactiveSessionProvider ofSessionSupplier(Supplier<Mutiny.Session> sessionSupplier) {
    return new ReactiveSessionProvider() {
      @Override
      public <R> Uni<R> withSession(Function<Mutiny.Session, Uni<R>> work) {
        return Uni.createFrom().deferred(() -> work.apply(sessionSupplier.get()));
      }
    };
  }

  /** Reuses the session bound to the current reactive stream, or opens one for the work. */
  static ReactiveSessionProvider ofSessionFactory(Mutiny.SessionFactory sessionFactory) {
    return new ReactiveSessionProvider() {
      @Override
      public <R> Uni<R> withSession(Function<Mutiny.Session, Uni<R>> work) {
        return Uni.createFrom().deferred(() -> sessionFactory.withSession(work));
      }
    };
  }
}
