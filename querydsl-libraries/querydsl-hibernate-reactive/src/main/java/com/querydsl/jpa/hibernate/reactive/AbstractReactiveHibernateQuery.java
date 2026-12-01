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

import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.Query;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.ReactiveFetchableQuery;
import com.querydsl.core.support.ReactiveFetchableSubQueryBase;
import com.querydsl.core.types.CollectionExpression;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.MapExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.JPAQueryMixin;
import com.querydsl.jpa.JPQLTemplates;
import io.smallrye.mutiny.Uni;
import java.util.List;
import org.hibernate.FlushMode;
import org.hibernate.LockMode;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Base class for Hibernate Reactive queries. The {@link Uni} methods are the primitives, the
 * Reactor methods of {@link ReactiveFetchableQuery} adapt them.
 *
 * @param <T> result type
 * @param <Q> concrete subtype
 */
public abstract class AbstractReactiveHibernateQuery<
        T, Q extends AbstractReactiveHibernateQuery<T, Q>>
    extends ReactiveFetchableSubQueryBase<T, Q> implements ReactiveFetchableQuery<T, Q>, Query<Q> {

  protected final JPAQueryMixin<Q> queryMixin;

  private final ReactiveHibernateExecutor executor;

  @SuppressWarnings("unchecked")
  protected AbstractReactiveHibernateQuery(
      ReactiveSessionHolder sessionHolder, JPQLTemplates templates, QueryMetadata metadata) {
    super(new JPAQueryMixin<>(metadata));
    super.queryMixin.setSelf((Q) this);
    this.queryMixin = (JPAQueryMixin<Q>) super.queryMixin;
    this.executor = new ReactiveHibernateExecutor(sessionHolder, templates);
  }

  protected ReactiveSessionHolder getSessionHolder() {
    return executor.getSessionHolder();
  }

  protected JPQLTemplates getTemplates() {
    return executor.getTemplates();
  }

  public Uni<List<T>> list() {
    return executor.list(getMetadata());
  }

  /** Fails with {@link NonUniqueResultException} for more than one row, emits null for none. */
  public Uni<T> one() {
    return list()
        .map(
            rows -> {
              if (rows.size() > 1) {
                throw new NonUniqueResultException();
              }
              return rows.isEmpty() ? null : rows.get(0);
            });
  }

  /** Emits the first row, or null for none, fetching a single row. */
  public Uni<T> first() {
    var metadata = getMetadata().clone();
    metadata.setLimit(1L);
    return executor.<T>list(metadata).map(rows -> rows.isEmpty() ? null : rows.get(0));
  }

  public Uni<Long> count() {
    return executor.count(getMetadata());
  }

  @Override
  public Flux<T> fetch() {
    return Mono.fromCompletionStage(() -> list().subscribeAsCompletionStage())
        .flatMapIterable(rows -> rows);
  }

  @Override
  public Mono<T> fetchOne() {
    return Mono.fromCompletionStage(() -> one().subscribeAsCompletionStage());
  }

  @Override
  public Mono<Long> fetchCount() {
    return Mono.fromCompletionStage(() -> count().subscribeAsCompletionStage());
  }

  @SuppressWarnings("unchecked")
  public Q setCacheable(boolean cacheable) {
    executor.cacheable = cacheable;
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  public Q setCacheRegion(String cacheRegion) {
    executor.cacheRegion = cacheRegion;
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  public Q setComment(String comment) {
    executor.comment = comment;
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  public Q setLockMode(Path<?> path, LockMode lockMode) {
    executor.lockModes.put(path, lockMode);
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  public Q setFlushMode(FlushMode flushMode) {
    executor.flushMode = flushMode;
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  public Q setReadOnly(boolean readOnly) {
    executor.readOnly = readOnly;
    return (Q) this;
  }

  protected void clone(AbstractReactiveHibernateQuery<?, ?> query) {
    executor.copyOptions(query.executor);
  }

  public abstract Q clone();

  @Override
  public String toString() {
    return executor.serialize(getMetadata(), false).toString().trim();
  }

  public Q fetchJoin() {
    return queryMixin.fetchJoin();
  }

  public Q from(EntityPath<?> arg) {
    return queryMixin.from(arg);
  }

  public Q from(EntityPath<?>... args) {
    return queryMixin.from(args);
  }

  @SuppressWarnings("unchecked")
  public <P> Q from(CollectionExpression<?, P> target, Path<P> alias) {
    return queryMixin.from(Expressions.as((Path) target, alias));
  }

  public <P> Q innerJoin(CollectionExpression<?, P> target) {
    return queryMixin.innerJoin(target);
  }

  public <P> Q innerJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return queryMixin.innerJoin(target, alias);
  }

  public <P> Q innerJoin(EntityPath<P> target) {
    return queryMixin.innerJoin(target);
  }

  public <P> Q innerJoin(EntityPath<P> target, Path<P> alias) {
    return queryMixin.innerJoin(target, alias);
  }

  public <P> Q innerJoin(MapExpression<?, P> target) {
    return queryMixin.innerJoin(target);
  }

  public <P> Q innerJoin(MapExpression<?, P> target, Path<P> alias) {
    return queryMixin.innerJoin(target, alias);
  }

  public <P> Q join(CollectionExpression<?, P> target) {
    return queryMixin.join(target);
  }

  public <P> Q join(CollectionExpression<?, P> target, Path<P> alias) {
    return queryMixin.join(target, alias);
  }

  public <P> Q join(EntityPath<P> target) {
    return queryMixin.join(target);
  }

  public <P> Q join(EntityPath<P> target, Path<P> alias) {
    return queryMixin.join(target, alias);
  }

  public <P> Q join(MapExpression<?, P> target) {
    return queryMixin.join(target);
  }

  public <P> Q join(MapExpression<?, P> target, Path<P> alias) {
    return queryMixin.join(target, alias);
  }

  public <P> Q leftJoin(CollectionExpression<?, P> target) {
    return queryMixin.leftJoin(target);
  }

  public <P> Q leftJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return queryMixin.leftJoin(target, alias);
  }

  public <P> Q leftJoin(EntityPath<P> target) {
    return queryMixin.leftJoin(target);
  }

  public <P> Q leftJoin(EntityPath<P> target, Path<P> alias) {
    return queryMixin.leftJoin(target, alias);
  }

  public <P> Q leftJoin(MapExpression<?, P> target) {
    return queryMixin.leftJoin(target);
  }

  public <P> Q leftJoin(MapExpression<?, P> target, Path<P> alias) {
    return queryMixin.leftJoin(target, alias);
  }

  public <P> Q rightJoin(CollectionExpression<?, P> target) {
    return queryMixin.rightJoin(target);
  }

  public <P> Q rightJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return queryMixin.rightJoin(target, alias);
  }

  public <P> Q rightJoin(EntityPath<P> target) {
    return queryMixin.rightJoin(target);
  }

  public <P> Q rightJoin(EntityPath<P> target, Path<P> alias) {
    return queryMixin.rightJoin(target, alias);
  }

  public <P> Q rightJoin(MapExpression<?, P> target) {
    return queryMixin.rightJoin(target);
  }

  public <P> Q rightJoin(MapExpression<?, P> target, Path<P> alias) {
    return queryMixin.rightJoin(target, alias);
  }

  public Q on(Predicate condition) {
    return queryMixin.on(condition);
  }

  public Q on(Predicate... conditions) {
    return queryMixin.on(conditions);
  }
}
