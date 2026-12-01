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
import com.querydsl.core.types.Path;
import com.querydsl.jpa.FactoryExpressionTransformer;
import com.querydsl.jpa.JPAQueryMixin;
import com.querydsl.jpa.JPQLSerializer;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.hibernate.HQLSerializer;
import com.querydsl.jpa.hibernate.HibernateUtil;
import io.smallrye.mutiny.Uni;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.hibernate.FlushMode;
import org.hibernate.LockMode;
import org.hibernate.reactive.mutiny.Mutiny;
import org.jetbrains.annotations.Nullable;

/** Serializes query metadata to HQL and runs it on a reactive session. */
final class ReactiveHibernateExecutor {

  private final ReactiveSessionHolder sessionHolder;

  private final JPQLTemplates templates;

  @Nullable Boolean cacheable, readOnly;
  @Nullable String cacheRegion, comment;

  @Nullable FlushMode flushMode;

  final Map<Path<?>, LockMode> lockModes = new HashMap<>();

  ReactiveHibernateExecutor(ReactiveSessionHolder sessionHolder, JPQLTemplates templates) {
    this.sessionHolder = sessionHolder;
    this.templates = templates;
  }

  ReactiveSessionHolder getSessionHolder() {
    return sessionHolder;
  }

  JPQLTemplates getTemplates() {
    return templates;
  }

  void copyOptions(ReactiveHibernateExecutor other) {
    cacheable = other.cacheable;
    readOnly = other.readOnly;
    cacheRegion = other.cacheRegion;
    comment = other.comment;
    flushMode = other.flushMode;
    lockModes.putAll(other.lockModes);
  }

  HQLSerializer serialize(QueryMetadata metadata, boolean forCount) {
    var serializer = new HQLSerializer(templates);
    serializer.serialize(metadata, forCount, null);
    return serializer;
  }

  <T> Uni<List<T>> list(QueryMetadata metadata) {
    return prepared(
        () -> {
          var statement = select(metadata, false);
          var modifiers = metadata.getModifiers();
          return sessionHolder.withSession(
              session -> {
                var query = statement.create(session);
                if (modifiers.getLimit() != null) {
                  query.setMaxResults(modifiers.getLimitAsInteger());
                }
                if (modifiers.getOffset() != null) {
                  query.setFirstResult(modifiers.getOffsetAsInteger());
                }
                return query.getResultList().map(rows -> this.<T>rows(rows, metadata));
              });
        });
  }

  Uni<Long> count(QueryMetadata metadata) {
    return prepared(
        () -> {
          if (!templates.isCountFromSubQuerySupported()
              && JPQLSerializer.isCountedOverSelectedRows(metadata)) {
            var unrestricted = metadata.clone();
            unrestricted.setModifiers(QueryModifiers.EMPTY);
            return list(unrestricted).map(rows -> (long) rows.size());
          }
          var statement = select(metadata, true);
          return sessionHolder.withSession(
              session ->
                  statement.create(session).getSingleResult().map(n -> ((Number) n).longValue()));
        });
  }

  Uni<Long> execute(Supplier<JPQLSerializer> serializer, QueryMetadata metadata) {
    return prepared(
        () -> {
          var hql = serializer.get();
          var values = values(hql, metadata);
          return sessionHolder.withSession(
              session -> {
                var query = session.createMutationQuery(hql.toString());
                for (var i = 0; i < values.size(); i++) {
                  query.setParameter(i + 1, values.get(i));
                }
                return query.executeUpdate().map(Integer::longValue);
              });
        });
  }

  private static <R> Uni<R> prepared(Supplier<Uni<R>> work) {
    try {
      return work.get();
    } catch (RuntimeException e) {
      return Uni.createFrom().failure(e);
    }
  }

  private Select select(QueryMetadata metadata, boolean forCount) {
    if (metadata.getJoins().isEmpty()) {
      throw new IllegalArgumentException("No sources given");
    }
    var serializer = serialize(metadata, forCount);
    var resultType =
        !forCount && metadata.getProjection() instanceof FactoryExpression
            ? Object[].class
            : Object.class;
    return new Select(serializer.toString(), resultType, values(serializer, metadata));
  }

  private static List<Object> values(JPQLSerializer serializer, QueryMetadata metadata) {
    List<Object> values = new ArrayList<>();
    HibernateUtil.setConstants(
        (position, value) -> values.add(bindable(value)),
        serializer.getConstants(),
        metadata.getParams());
    return values;
  }

  private static Object bindable(Object value) {
    if (value instanceof Object[] array && !(value instanceof Byte[])) {
      return Arrays.asList(array);
    }
    return value;
  }

  @SuppressWarnings("unchecked")
  private <T> List<T> rows(List<?> rows, QueryMetadata metadata) {
    List<?> results = rows;
    if (metadata.getProjection() instanceof FactoryExpression<?> factory) {
      var transformer = new FactoryExpressionTransformer(factory);
      results =
          rows.stream()
              .map(row -> transformer.transformTuple((Object[]) row, null))
              .collect(Collectors.toList());
    }
    if (metadata.getJoins().stream()
        .anyMatch(join -> join.getFlags().contains(JPAQueryMixin.FETCH))) {
      results = new ArrayList<>(new LinkedHashSet<>(results));
    }
    return (List<T>) results;
  }

  private final class Select {

    private final String hql;

    private final Class<?> resultType;

    private final List<Object> values;

    private Select(String hql, Class<?> resultType, List<Object> values) {
      this.hql = hql;
      this.resultType = resultType;
      this.values = values;
    }

    private Mutiny.SelectionQuery<?> create(Mutiny.Session session) {
      Mutiny.SelectionQuery<?> query = session.createSelectionQuery(hql, resultType);
      for (var i = 0; i < values.size(); i++) {
        query.setParameter(i + 1, values.get(i));
      }
      if (cacheable != null) {
        query.setCacheable(cacheable);
      }
      if (cacheRegion != null) {
        query.setCacheRegion(cacheRegion);
      }
      if (comment != null) {
        query.setComment(comment);
      }
      if (readOnly != null) {
        query.setReadOnly(readOnly);
      }
      if (flushMode != null) {
        query.setFlushMode(flushMode);
      }
      lockModes.forEach((path, lockMode) -> query.setLockMode(path.toString(), lockMode));
      return query;
    }
  }
}
