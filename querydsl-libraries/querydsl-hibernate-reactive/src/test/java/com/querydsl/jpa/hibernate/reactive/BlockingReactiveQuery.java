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

import com.querydsl.core.CloseableIterator;
import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.QueryResults;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.jpa.HQLTemplates;
import com.querydsl.jpa.JPAQueryBase;
import com.querydsl.jpa.JPQLSerializer;
import com.querydsl.jpa.ScrollableResultsIterator;
import com.querydsl.jpa.hibernate.HQLSerializer;
import java.util.List;

/** Runs the blocking query API of the JPA test suite through the reactive executor. */
class BlockingReactiveQuery<T> extends JPAQueryBase<T, BlockingReactiveQuery<T>> {

  private final VertxBoundSession boundSession;

  private final ReactiveHibernateExecutor executor;

  BlockingReactiveQuery(VertxBoundSession boundSession) {
    this(boundSession, new DefaultQueryMetadata());
  }

  BlockingReactiveQuery(VertxBoundSession boundSession, QueryMetadata metadata) {
    super(metadata, HQLTemplates.DEFAULT);
    this.boundSession = boundSession;
    this.executor =
        new ReactiveHibernateExecutor(
            ReactiveSessionProvider.ofSession(boundSession.session()), HQLTemplates.DEFAULT);
  }

  @Override
  public List<T> fetch() {
    return boundSession.runOnContextAndAwait(
        () -> executor.selectResultList(getMetadata(), new QueryOptions()));
  }

  @Override
  public T fetchOne() {
    var rows = fetch();
    if (rows.size() > 1) {
      throw new NonUniqueResultException();
    }
    return rows.isEmpty() ? null : rows.get(0);
  }

  @Override
  public long fetchCount() {
    return boundSession.runOnContextAndAwait(
        () -> executor.count(getMetadata(), new QueryOptions()));
  }

  @Override
  public QueryResults<T> fetchResults() {
    var total = fetchCount();
    return total > 0
        ? new QueryResults<>(fetch(), getMetadata().getModifiers(), total)
        : QueryResults.emptyResults();
  }

  @Override
  public CloseableIterator<T> iterate() {
    return new ScrollableResultsIterator<>(fetch());
  }

  @Override
  protected JPQLSerializer createSerializer() {
    return new HQLSerializer(getTemplates());
  }

  @Override
  protected void reset() {}

  @Override
  public BlockingReactiveQuery<T> clone() {
    return new BlockingReactiveQuery<>(boundSession, getMetadata().clone());
  }

  @Override
  public <U> BlockingReactiveQuery<U> select(Expression<U> expr) {
    queryMixin.setProjection(expr);
    @SuppressWarnings("unchecked")
    var queryWithProjectedType = (BlockingReactiveQuery<U>) this;
    return queryWithProjectedType;
  }

  @Override
  public BlockingReactiveQuery<Tuple> select(Expression<?>... exprs) {
    queryMixin.setProjection(exprs);
    @SuppressWarnings("unchecked")
    var tupleQuery = (BlockingReactiveQuery<Tuple>) this;
    return tupleQuery;
  }
}
