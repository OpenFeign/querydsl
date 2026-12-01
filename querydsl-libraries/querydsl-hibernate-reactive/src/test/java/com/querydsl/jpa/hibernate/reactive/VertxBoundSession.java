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
import io.vertx.core.Context;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;
import org.hibernate.reactive.mutiny.Mutiny;

/** A reactive session and the Vert.x context that opened it, the only one allowed to use it. */
record VertxBoundSession(Context vertxContext, Mutiny.Session session) {

  <T> T runOnContextAndAwait(Supplier<Uni<T>> reactiveOperation) {
    return runOnContextAndAwait(vertxContext, reactiveOperation);
  }

  static <T> T runOnContextAndAwait(Context vertxContext, Supplier<Uni<T>> reactiveOperation) {
    var completionOfOperation = new CompletableFuture<T>();
    vertxContext.runOnContext(
        ignored -> {
          try {
            reactiveOperation
                .get()
                .subscribe()
                .with(
                    completionOfOperation::complete, completionOfOperation::completeExceptionally);
          } catch (RuntimeException e) {
            completionOfOperation.completeExceptionally(e);
          }
        });
    try {
      return completionOfOperation.join();
    } catch (CompletionException e) {
      if (e.getCause() instanceof RuntimeException cause) {
        throw cause;
      }
      throw e;
    }
  }
}
