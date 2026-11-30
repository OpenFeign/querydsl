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
package com.querydsl.r2dbc;

import com.querydsl.core.Query;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.sql.SQLJoinableQuery;

/**
 * {@code SQLCommonQuery} is a common interface for SQLQuery and SQLSubQuery
 *
 * @param <Q> concrete type
 * @author mc_fish
 */
@Deprecated
public interface R2DBCCommonQuery<Q extends R2DBCCommonQuery<Q>>
    extends Query<Q>, SQLJoinableQuery<Q> {

  /**
   * Defines the sources of the query
   *
   * @param o from
   * @return the current object
   */
  default Q from(Expression<?>... o) {
    return getQueryMixin().from(o);
  }

  /**
   * Adds a full join to the given target
   *
   * @param <E> E
   * @param o full join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q fullJoin(R2DBCRelationalFunctionCall<E> o, Path<E> alias) {
    return getQueryMixin().fullJoin(o, alias);
  }

  /**
   * Adds a inner join to the given target
   *
   * @param <E> E
   * @param o relational function call
   * @param alias alias
   * @return the current object
   */
  default <E> Q innerJoin(R2DBCRelationalFunctionCall<E> o, Path<E> alias) {
    return getQueryMixin().innerJoin(o, alias);
  }

  /**
   * Adds a join to the given target
   *
   * @param <E> E
   * @param o join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q join(R2DBCRelationalFunctionCall<E> o, Path<E> alias) {
    return getQueryMixin().join(o, alias);
  }

  /**
   * Adds a left join to the given target
   *
   * @param <E> E
   * @param o relational function call
   * @param alias alias
   * @return the current object
   */
  default <E> Q leftJoin(R2DBCRelationalFunctionCall<E> o, Path<E> alias) {
    return getQueryMixin().leftJoin(o, alias);
  }

  /**
   * Adds a full join to the given target
   *
   * @param <E> E
   * @param o relational function call
   * @param alias alias
   * @return the current object
   */
  default <E> Q rightJoin(R2DBCRelationalFunctionCall<E> o, Path<E> alias) {
    return getQueryMixin().rightJoin(o, alias);
  }
}
