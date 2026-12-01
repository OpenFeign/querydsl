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

import com.querydsl.core.dml.ReactiveUpdateClause;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.JPQLUpdateBuilder;
import com.querydsl.jpa.hibernate.HQLSerializer;
import io.smallrye.mutiny.Uni;
import java.util.List;
import reactor.core.publisher.Mono;

/** Update clause for Hibernate Reactive */
public class ReactiveHibernateUpdateClause
    implements ReactiveUpdateClause<ReactiveHibernateUpdateClause> {

  private final JPQLUpdateBuilder updateBuilder;

  private final ReactiveHibernateExecutor executor;

  public ReactiveHibernateUpdateClause(
      ReactiveSessionProvider sessionProvider, EntityPath<?> entity, JPQLTemplates templates) {
    this.updateBuilder = new JPQLUpdateBuilder(entity);
    this.executor = new ReactiveHibernateExecutor(sessionProvider, templates);
  }

  public Uni<Long> executeAsUni() {
    return executor.executeDmlReturningAffectedRows(
        () -> updateBuilder.serializeUpdateInto(new HQLSerializer(executor.templates())),
        updateBuilder.getMetadata());
  }

  @Override
  public Mono<Long> execute() {
    return toMonoOnVertxContext(this::executeAsUni);
  }

  @Override
  public <T> ReactiveHibernateUpdateClause set(Path<T> path, T value) {
    updateBuilder.set(path, value);
    return this;
  }

  @Override
  public <T> ReactiveHibernateUpdateClause set(Path<T> path, Expression<? extends T> expression) {
    updateBuilder.set(path, expression);
    return this;
  }

  @Override
  public <T> ReactiveHibernateUpdateClause setNull(Path<T> path) {
    updateBuilder.setNull(path);
    return this;
  }

  @Override
  public ReactiveHibernateUpdateClause set(List<? extends Path<?>> paths, List<?> values) {
    updateBuilder.set(paths, values);
    return this;
  }

  @Override
  public ReactiveHibernateUpdateClause where(Predicate... predicates) {
    updateBuilder.where(predicates);
    return this;
  }

  @Override
  public boolean isEmpty() {
    return updateBuilder.hasNoAssignments();
  }

  @Override
  public String toString() {
    return updateBuilder.serializeUpdateInto(new HQLSerializer(executor.templates())).toString();
  }
}
