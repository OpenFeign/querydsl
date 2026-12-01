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

import com.querydsl.core.JoinType;
import com.querydsl.core.dml.ReactiveDeleteClause;
import com.querydsl.core.support.QueryMixin;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Predicate;
import com.querydsl.jpa.JPAQueryMixin;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.hibernate.HQLSerializer;
import io.smallrye.mutiny.Uni;
import reactor.core.publisher.Mono;

/** Delete clause for Hibernate Reactive */
public class ReactiveHibernateDeleteClause
    implements ReactiveDeleteClause<ReactiveHibernateDeleteClause> {

  private final QueryMixin<?> queryMixin = new JPAQueryMixin<Void>();

  private final ReactiveHibernateExecutor executor;

  public ReactiveHibernateDeleteClause(
      ReactiveSessionProvider sessionProvider, EntityPath<?> entity, JPQLTemplates templates) {
    this.executor = new ReactiveHibernateExecutor(sessionProvider, templates);
    queryMixin.addJoin(JoinType.DEFAULT, entity);
  }

  public Uni<Long> executeAsUni() {
    return executor.executeDmlReturningAffectedRows(
        this::serializeDelete, queryMixin.getMetadata());
  }

  @Override
  public Mono<Long> execute() {
    return toMonoOnVertxContext(this::executeAsUni);
  }

  @Override
  public ReactiveHibernateDeleteClause where(Predicate... predicates) {
    for (Predicate predicate : predicates) {
      queryMixin.where(predicate);
    }
    return this;
  }

  private HQLSerializer serializeDelete() {
    var serializer = new HQLSerializer(executor.templates());
    serializer.serializeForDelete(queryMixin.getMetadata());
    return serializer;
  }

  @Override
  public String toString() {
    return serializeDelete().toString();
  }
}
