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

import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.core.types.dsl.SimplePath;
import com.querydsl.sql.RelationalFunctionCall;

/**
 * The result of a SQL Server {@code CONTAINSTABLE} or {@code FREETEXTTABLE} call, with its {@code
 * KEY} and {@code RANK} columns. Join it with {@code innerJoin(table.function(), table.alias())}.
 */
public final class FullTextTable {

  private final RelationalFunctionCall<Object> function;

  private final PathBuilder<Object> alias;

  FullTextTable(RelationalFunctionCall<Object> function, String alias) {
    this.function = function;
    this.alias = new PathBuilder<>(Object.class, alias);
  }

  public RelationalFunctionCall<Object> function() {
    return function;
  }

  public PathBuilder<Object> alias() {
    return alias;
  }

  /** The full-text key of the matching row, which is the unique key of the indexed table */
  public <K> SimplePath<K> key(Class<K> type) {
    return Expressions.simplePath(type, alias, "KEY");
  }

  public NumberPath<Integer> rank() {
    return Expressions.numberPath(Integer.class, alias, "RANK");
  }
}
