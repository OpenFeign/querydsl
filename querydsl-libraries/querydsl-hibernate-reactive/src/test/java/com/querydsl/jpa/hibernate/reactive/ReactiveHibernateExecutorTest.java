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

import static com.querydsl.jpa.hibernate.reactive.ReactiveHibernateExecutor.toMonoOnVertxContext;
import static org.assertj.core.api.Assertions.assertThat;

import io.smallrye.mutiny.Uni;
import io.smallrye.mutiny.subscription.UniEmitter;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ReactiveHibernateExecutorTest {

  private static final String EMITTER_THREAD = "uni-emitter";

  private static final Duration SIGNAL_TIMEOUT = Duration.ofSeconds(10);

  private final ExecutorService emitterExecutor =
      Executors.newSingleThreadExecutor(task -> new Thread(task, EMITTER_THREAD));

  @AfterEach
  void shutDownEmitter() {
    emitterExecutor.shutdownNow();
  }

  private <T> Uni<T> settledOnEmitterThreadBeforeSubscribeReturns(
      Consumer<UniEmitter<? super T>> settle) {
    return Uni.createFrom()
        .emitter(emitter ->
            CompletableFuture.runAsync(() -> settle.accept(emitter), emitterExecutor).join());
  }

  @Test
  void item_of_uni_settled_before_subscribe_returns_is_emitted_on_the_thread_of_the_uni() {
    var threadOfItem = new CompletableFuture<String>();
    Uni<String> uni = settledOnEmitterThreadBeforeSubscribeReturns(emitter -> emitter.complete(""));
    toMonoOnVertxContext(() -> uni)
        .subscribe(item -> threadOfItem.complete(Thread.currentThread().getName()));
    assertThat(threadOfItem).succeedsWithin(SIGNAL_TIMEOUT).isEqualTo(EMITTER_THREAD);
  }

  @Test
  void failure_of_uni_settled_before_subscribe_returns_is_emitted_on_the_thread_of_the_uni() {
    var threadOfFailure = new CompletableFuture<String>();
    Uni<String> uni =
        settledOnEmitterThreadBeforeSubscribeReturns(
            emitter -> emitter.fail(new IllegalStateException("settled early")));
    toMonoOnVertxContext(() -> uni)
        .subscribe(
            item -> {}, failure -> threadOfFailure.complete(Thread.currentThread().getName()));
    assertThat(threadOfFailure).succeedsWithin(SIGNAL_TIMEOUT).isEqualTo(EMITTER_THREAD);
  }

  @Test
  void disposing_the_mono_cancels_the_uni_subscription() {
    var uniCancelled = new AtomicBoolean();
    Uni<String> neverSettled =
        Uni.createFrom().<String>nothing().onCancellation().invoke(() -> uniCancelled.set(true));
    var subscription = toMonoOnVertxContext(() -> neverSettled).subscribe();
    assertThat(uniCancelled).isFalse();
    subscription.dispose();
    assertThat(uniCancelled).isTrue();
  }
}
