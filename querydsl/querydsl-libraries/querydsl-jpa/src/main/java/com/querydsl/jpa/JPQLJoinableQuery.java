/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.jpa;

import com.querydsl.core.types.CollectionExpression;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.MapExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import org.jetbrains.annotations.ApiStatus;

/**
 * Sources and joins of a JPQL query, for queries that cannot extend {@link JPAQueryBase}
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface JPQLJoinableQuery<Q extends JPQLJoinableQuery<Q>> {

  @ApiStatus.Internal
  JPAQueryMixin<Q> getQueryMixin();

  default Q fetchJoin() {
    return getQueryMixin().fetchJoin();
  }

  default Q from(EntityPath<?> arg) {
    return getQueryMixin().from(arg);
  }

  default Q from(EntityPath<?>... args) {
    return getQueryMixin().from(args);
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  default <P> Q from(CollectionExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().from(Expressions.as((Path) target, alias));
  }

  default <P> Q innerJoin(CollectionExpression<?, P> target) {
    return getQueryMixin().innerJoin(target);
  }

  default <P> Q innerJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().innerJoin(target, alias);
  }

  default <P> Q innerJoin(EntityPath<P> target) {
    return getQueryMixin().innerJoin(target);
  }

  default <P> Q innerJoin(EntityPath<P> target, Path<P> alias) {
    return getQueryMixin().innerJoin(target, alias);
  }

  default <P> Q innerJoin(MapExpression<?, P> target) {
    return getQueryMixin().innerJoin(target);
  }

  default <P> Q innerJoin(MapExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().innerJoin(target, alias);
  }

  default <P> Q join(CollectionExpression<?, P> target) {
    return getQueryMixin().join(target);
  }

  default <P> Q join(CollectionExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().join(target, alias);
  }

  default <P> Q join(EntityPath<P> target) {
    return getQueryMixin().join(target);
  }

  default <P> Q join(EntityPath<P> target, Path<P> alias) {
    return getQueryMixin().join(target, alias);
  }

  default <P> Q join(MapExpression<?, P> target) {
    return getQueryMixin().join(target);
  }

  default <P> Q join(MapExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().join(target, alias);
  }

  default <P> Q leftJoin(CollectionExpression<?, P> target) {
    return getQueryMixin().leftJoin(target);
  }

  default <P> Q leftJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().leftJoin(target, alias);
  }

  default <P> Q leftJoin(EntityPath<P> target) {
    return getQueryMixin().leftJoin(target);
  }

  default <P> Q leftJoin(EntityPath<P> target, Path<P> alias) {
    return getQueryMixin().leftJoin(target, alias);
  }

  default <P> Q leftJoin(MapExpression<?, P> target) {
    return getQueryMixin().leftJoin(target);
  }

  default <P> Q leftJoin(MapExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().leftJoin(target, alias);
  }

  default <P> Q rightJoin(CollectionExpression<?, P> target) {
    return getQueryMixin().rightJoin(target);
  }

  default <P> Q rightJoin(CollectionExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().rightJoin(target, alias);
  }

  default <P> Q rightJoin(EntityPath<P> target) {
    return getQueryMixin().rightJoin(target);
  }

  default <P> Q rightJoin(EntityPath<P> target, Path<P> alias) {
    return getQueryMixin().rightJoin(target, alias);
  }

  default <P> Q rightJoin(MapExpression<?, P> target) {
    return getQueryMixin().rightJoin(target);
  }

  default <P> Q rightJoin(MapExpression<?, P> target, Path<P> alias) {
    return getQueryMixin().rightJoin(target, alias);
  }

  default Q on(Predicate condition) {
    return getQueryMixin().on(condition);
  }

  default Q on(Predicate... conditions) {
    return getQueryMixin().on(conditions);
  }
}
