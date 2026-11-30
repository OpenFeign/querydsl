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
package com.querydsl.sql.fulltext;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.BooleanOperation;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import java.io.Serial;

/**
 * {@code MatchAgainstExpression} is a MySQL or MariaDB {@code MATCH (...) AGAINST (...)} search. It
 * is a predicate, and {@link #relevance()} returns the same search as a relevance score.
 */
public class MatchAgainstExpression extends BooleanOperation {

  @Serial private static final long serialVersionUID = -1580214532874104722L;

  MatchAgainstExpression(FullTextOps mode, Expression<?> columns, Expression<String> text) {
    super(mode, columns, text);
  }

  public NumberExpression<Double> relevance() {
    return Expressions.numberOperation(
        Double.class, getOperator(), getArgs().toArray(new Expression<?>[0]));
  }
}
