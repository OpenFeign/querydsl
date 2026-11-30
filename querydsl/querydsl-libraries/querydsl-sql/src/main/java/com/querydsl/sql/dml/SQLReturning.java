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
package com.querydsl.sql.dml;

import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.FactoryExpressionUtils;
import com.querydsl.sql.SQLBindings;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/** A data modifying statement with a RETURNING projection; every fetch executes the statement */
@Deprecated
public class SQLReturning<T> {

  private final Supplier<List<T>> executor;

  private final Supplier<List<SQLBindings>> bindings;

  public SQLReturning(Supplier<List<T>> executor, Supplier<List<SQLBindings>> bindings) {
    this.executor = executor;
    this.bindings = bindings;
  }

  static <T> Expression<T> projection(Expression<T> expr) {
    if (expr instanceof FactoryExpression<T> factory) {
      return FactoryExpressionUtils.wrap(factory);
    }
    return expr;
  }

  public List<T> fetch() {
    return executor.get();
  }

  @Nullable
  public T fetchOne() {
    var rows = fetch();
    if (rows.size() > 1) {
      throw new NonUniqueResultException("Statement returned " + rows.size() + " rows");
    }
    return rows.isEmpty() ? null : rows.get(0);
  }

  @Nullable
  public T fetchFirst() {
    var rows = fetch();
    return rows.isEmpty() ? null : rows.get(0);
  }

  public List<SQLBindings> getSQL() {
    return bindings.get();
  }

  @Override
  public String toString() {
    return getSQL().stream().map(SQLBindings::getSQL).collect(Collectors.joining(";\n"));
  }
}
