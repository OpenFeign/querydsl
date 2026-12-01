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

import com.querydsl.core.Query;
import com.querydsl.core.Tuple;
import com.querydsl.core.support.ExtendedSubQuery;
import com.querydsl.core.types.Expression;

/**
 * JPQL query that can be used as a subquery
 *
 * @param <T> result type
 * @param <Q> concrete query type
 */
@Deprecated
public interface JPQLSubQuery<T, Q extends JPQLSubQuery<T, Q>>
    extends ExtendedSubQuery<T>, Query<Q>, JPQLJoinableQuery<Q> {

  Q clone();

  <U> JPQLSubQuery<U, ?> select(Expression<U> expr);

  JPQLSubQuery<Tuple, ?> select(Expression<?>... exprs);
}
