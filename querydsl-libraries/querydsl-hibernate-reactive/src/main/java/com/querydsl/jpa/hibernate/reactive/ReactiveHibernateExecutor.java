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

import com.querydsl.core.QueryMetadata;
import com.querydsl.core.QueryModifiers;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.jpa.FactoryExpressionTransformer;
import com.querydsl.jpa.JPAQueryMixin;
import com.querydsl.jpa.JPQLSerializer;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.hibernate.HQLSerializer;
import com.querydsl.jpa.hibernate.HibernateUtil;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Context;
import io.vertx.core.Vertx;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.hibernate.reactive.mutiny.Mutiny;
import org.jetbrains.annotations.Nullable;
import reactor.core.publisher.Mono;

record ReactiveHibernateExecutor(ReactiveSessionProvider sessionProvider, JPQLTemplates templates) {

  static <T> Mono<T> toMonoOnVertxContext(Supplier<Uni<T>> uniSupplier) {
    var vertxContextAtAssembly = Vertx.currentContext();
    return Mono.fromCompletionStage(
        () ->
            subscribeOnVertxContext(vertxContextAtAssembly, uniSupplier)
                .subscribeAsCompletionStage());
  }

  private static <T> Uni<T> subscribeOnVertxContext(
      @Nullable Context vertxContext, Supplier<Uni<T>> uniSupplier) {
    if (vertxContext == null || Vertx.currentContext() != null) {
      return uniSupplier.get();
    }
    return Uni.createFrom()
        .deferred(uniSupplier::get)
        .runSubscriptionOn(task -> vertxContext.runOnContext(ignored -> task.run()));
  }

  HQLSerializer serializeSelectToHql(QueryMetadata metadata, boolean forCount) {
    var serializer = new HQLSerializer(templates);
    serializer.serialize(metadata, forCount, null);
    return serializer;
  }

  <T> Uni<List<T>> selectResultList(QueryMetadata metadata, QueryOptions options) {
    return failOnThrow(
        () -> {
          var statement = buildSelectStatement(metadata, false, options);
          var modifiers = metadata.getModifiers();
          return sessionProvider.withSession(
              session -> {
                var query = statement.createConfiguredSelectionQuery(session);
                if (modifiers.getLimit() != null) {
                  query.setMaxResults(modifiers.getLimitAsInteger());
                }
                if (modifiers.getOffset() != null) {
                  query.setFirstResult(modifiers.getOffsetAsInteger());
                }
                return query.getResultList().map(rawRows -> this.<T>projectRows(rawRows, metadata));
              });
        });
  }

  Uni<Long> count(QueryMetadata metadata, QueryOptions options) {
    return failOnThrow(
        () -> {
          if (JPQLSerializer.isCountedInMemory(templates, metadata)) {
            var unrestricted = metadata.clone();
            unrestricted.setModifiers(QueryModifiers.EMPTY);
            return selectResultList(unrestricted, options).map(rows -> (long) rows.size());
          }
          var statement = buildSelectStatement(metadata, true, options);
          return sessionProvider.withSession(
              session ->
                  statement
                      .createConfiguredSelectionQuery(session)
                      .getSingleResult()
                      .map(n -> ((Number) n).longValue()));
        });
  }

  Uni<Long> executeDmlReturningAffectedRows(
      Supplier<JPQLSerializer> serializerSupplier, QueryMetadata metadata) {
    return failOnThrow(
        () -> {
          var jpqlSerializer = serializerSupplier.get();
          var parameterValues =
              HibernateUtil.resolveConstants(jpqlSerializer.getConstants(), metadata.getParams());
          return sessionProvider.withSession(
              session -> {
                var query = session.createMutationQuery(jpqlSerializer.toString());
                for (var i = 0; i < parameterValues.size(); i++) {
                  query.setParameter(i + 1, parameterValues.get(i));
                }
                return query.executeUpdate().map(Integer::longValue);
              });
        });
  }

  private static <R> Uni<R> failOnThrow(Supplier<Uni<R>> uniSupplier) {
    try {
      return uniSupplier.get();
    } catch (RuntimeException e) {
      return Uni.createFrom().failure(e);
    }
  }

  private PreparedSelect buildSelectStatement(
      QueryMetadata metadata, boolean forCount, QueryOptions options) {
    if (metadata.getJoins().isEmpty()) {
      throw new IllegalArgumentException("No sources given");
    }
    var serializer = serializeSelectToHql(metadata, forCount);
    var resultType =
        !forCount && metadata.getProjection() instanceof FactoryExpression
            ? Object[].class
            : Object.class;
    return new PreparedSelect(
        serializer.toString(),
        resultType,
        HibernateUtil.resolveConstants(serializer.getConstants(), metadata.getParams()),
        options);
  }

  @SuppressWarnings("unchecked")
  private <T> List<T> projectRows(List<?> rawRows, QueryMetadata metadata) {
    List<?> projected = rawRows;
    if (metadata.getProjection() instanceof FactoryExpression<?> factory) {
      var transformer = new FactoryExpressionTransformer(factory);
      projected =
          rawRows.stream()
              .map(row -> transformer.transformTuple((Object[]) row, null))
              .collect(Collectors.toList());
    }
    if (JPAQueryMixin.hasFetchJoin(metadata)) {
      projected = new ArrayList<>(new LinkedHashSet<>(projected));
    }
    return (List<T>) projected;
  }

  private record PreparedSelect(
      String hql, Class<?> resultType, List<Object> parameterValues, QueryOptions options) {

    private Mutiny.SelectionQuery<?> createConfiguredSelectionQuery(Mutiny.Session session) {
      Mutiny.SelectionQuery<?> query = session.createSelectionQuery(hql, resultType);
      for (var i = 0; i < parameterValues.size(); i++) {
        query.setParameter(i + 1, parameterValues.get(i));
      }
      return options.applyTo(query);
    }
  }
}
