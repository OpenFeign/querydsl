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

import com.querydsl.core.QueryFactory;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.jpa.HQLTemplates;
import com.querydsl.jpa.JPQLTemplates;
import org.hibernate.reactive.mutiny.Mutiny;

/** Factory for Hibernate Reactive queries and clauses */
public class ReactiveHibernateQueryFactory implements QueryFactory<ReactiveHibernateQuery<?>> {

  private final ReactiveSessionHolder sessionHolder;

  private final JPQLTemplates templates;

  public ReactiveHibernateQueryFactory(Mutiny.SessionFactory sessionFactory) {
    this(ReactiveSessionHolder.of(sessionFactory));
  }

  public ReactiveHibernateQueryFactory(ReactiveSessionHolder sessionHolder) {
    this(HQLTemplates.DEFAULT, sessionHolder);
  }

  public ReactiveHibernateQueryFactory(
      JPQLTemplates templates, ReactiveSessionHolder sessionHolder) {
    this.sessionHolder = sessionHolder;
    this.templates = templates;
  }

  public <T> ReactiveHibernateQuery<T> select(Expression<T> expr) {
    return query().select(expr);
  }

  public ReactiveHibernateQuery<Tuple> select(Expression<?>... exprs) {
    return query().select(exprs);
  }

  public <T> ReactiveHibernateQuery<T> selectDistinct(Expression<T> expr) {
    return select(expr).distinct();
  }

  public ReactiveHibernateQuery<Tuple> selectDistinct(Expression<?>... exprs) {
    return select(exprs).distinct();
  }

  public ReactiveHibernateQuery<Integer> selectOne() {
    return select(Expressions.ONE);
  }

  public ReactiveHibernateQuery<Integer> selectZero() {
    return select(Expressions.ZERO);
  }

  public <T> ReactiveHibernateQuery<T> selectFrom(EntityPath<T> from) {
    return select(from).from(from);
  }

  public ReactiveHibernateQuery<?> from(EntityPath<?> from) {
    return query().from(from);
  }

  public ReactiveHibernateQuery<?> from(EntityPath<?>... from) {
    return query().from(from);
  }

  public ReactiveHibernateUpdateClause update(EntityPath<?> path) {
    return new ReactiveHibernateUpdateClause(sessionHolder, path, templates);
  }

  public ReactiveHibernateDeleteClause delete(EntityPath<?> path) {
    return new ReactiveHibernateDeleteClause(sessionHolder, path, templates);
  }

  @Override
  public ReactiveHibernateQuery<?> query() {
    return new ReactiveHibernateQuery<Void>(sessionHolder, templates);
  }
}
