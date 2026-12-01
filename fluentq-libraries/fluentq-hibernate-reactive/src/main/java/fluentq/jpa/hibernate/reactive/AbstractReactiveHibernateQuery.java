/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.jpa.hibernate.reactive;

import static fluentq.jpa.hibernate.reactive.ReactiveHibernateExecutor.toMonoOnVertxContext;

import fluentq.core.NonUniqueResultException;
import fluentq.core.Query;
import fluentq.core.QueryMetadata;
import fluentq.core.ReactiveFetchableQuery;
import fluentq.core.support.ReactiveFetchableSubQueryBase;
import fluentq.core.types.Path;
import fluentq.jpa.JPAQueryMixin;
import fluentq.jpa.JPQLJoinableQuery;
import fluentq.jpa.JPQLTemplates;
import fluentq.jpa.hibernate.HibernateOptionsQuery;
import fluentq.jpa.hibernate.HibernateQueryOptions;
import io.smallrye.mutiny.Uni;
import java.util.List;
import org.hibernate.LockMode;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Base class for Hibernate Reactive queries. The {@link Uni} methods are the primitives. The
 * Reactor methods of {@link ReactiveFetchableQuery} adapt them.
 */
public abstract class AbstractReactiveHibernateQuery<
        T, Q extends AbstractReactiveHibernateQuery<T, Q>>
    extends ReactiveFetchableSubQueryBase<T, Q>
    implements ReactiveFetchableQuery<T, Q>,
        Query<Q>,
        JPQLJoinableQuery<Q>,
        HibernateOptionsQuery<Q> {

  private final ReactiveHibernateExecutor executor;

  private final QueryOptions options = new QueryOptions();

  @SuppressWarnings("unchecked")
  protected AbstractReactiveHibernateQuery(
      ReactiveSessionProvider sessionProvider, JPQLTemplates templates, QueryMetadata metadata) {
    super(new JPAQueryMixin<>(metadata));
    queryMixin.setSelf((Q) this);
    this.executor = new ReactiveHibernateExecutor(sessionProvider, templates);
  }

  @SuppressWarnings("unchecked")
  @Override
  public JPAQueryMixin<Q> getQueryMixin() {
    return (JPAQueryMixin<Q>) queryMixin;
  }

  @Override
  public HibernateQueryOptions getHibernateOptions() {
    return options.hibernateOptions;
  }

  protected ReactiveSessionProvider getSessionProvider() {
    return executor.sessionProvider();
  }

  protected JPQLTemplates getTemplates() {
    return executor.templates();
  }

  public Uni<List<T>> list() {
    return executor.selectResultList(getMetadata(), options.copy());
  }

  /**
   * Fails with {@link NonUniqueResultException} if there is more than one row. Emits null if there
   * are no rows.
   */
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

  public Uni<T> first() {
    var metadata = getMetadata().clone();
    metadata.setLimit(1L);
    return executor
        .<T>selectResultList(metadata, options.copy())
        .map(rows -> rows.isEmpty() ? null : rows.get(0));
  }

  public Uni<Long> count() {
    return executor.count(getMetadata(), options.copy());
  }

  @Override
  public Flux<T> fetch() {
    return toMonoOnVertxContext(this::list).flatMapIterable(rows -> rows);
  }

  @Override
  public Mono<T> fetchOne() {
    return toMonoOnVertxContext(this::one);
  }

  @Override
  public Mono<Long> fetchCount() {
    return toMonoOnVertxContext(this::count);
  }

  public Q setLockMode(Path<?> path, LockMode lockMode) {
    options.lockModes.put(path, lockMode);
    return queryMixin.getSelf();
  }

  protected void clone(Q query) {
    options.copyFrom(((AbstractReactiveHibernateQuery<?, ?>) query).options);
  }

  public abstract Q clone();

  @Override
  public String toString() {
    return executor.serializeSelectToHql(getMetadata(), false).toString().trim();
  }
}
