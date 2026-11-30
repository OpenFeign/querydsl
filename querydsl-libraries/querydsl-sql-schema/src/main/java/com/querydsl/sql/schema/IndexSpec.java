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
package com.querydsl.sql.schema;

import com.querydsl.core.types.Predicate;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** Options of an index declared on a {@link Table}. */
public final class IndexSpec {

  private boolean unique;

  @Nullable private Predicate whereCondition;

  @Nullable private IndexMethod method;

  IndexSpec() {}

  public IndexSpec unique() {
    unique = true;
    return this;
  }

  /** Index only the rows matching the condition. */
  public IndexSpec where(Predicate condition) {
    whereCondition = condition;
    return this;
  }

  public IndexSpec using(IndexMethod method) {
    this.method = method;
    return this;
  }

  DeclaredIndex toDeclaration(String name, List<String> columnNames) {
    return new DeclaredIndex(name, columnNames, unique, whereCondition, method);
  }
}
