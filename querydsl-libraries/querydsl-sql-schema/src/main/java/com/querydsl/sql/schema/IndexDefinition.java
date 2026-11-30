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
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** A declared index, optionally unique or partial. */
public final class IndexDefinition implements Serializable {

  @Serial private static final long serialVersionUID = -6050436127913425806L;

  private final String name;

  private final List<String> columns;

  private boolean unique;

  @Nullable private Predicate where;

  @Nullable private IndexMethod method;

  IndexDefinition(String name, List<String> columns, boolean unique) {
    this.name = name;
    this.columns = List.copyOf(columns);
    this.unique = unique;
  }

  public IndexDefinition unique() {
    unique = true;
    return this;
  }

  public IndexDefinition using(IndexMethod method) {
    this.method = method;
    return this;
  }

  /** Index only the rows matching the condition. */
  public IndexDefinition where(Predicate condition) {
    where = condition;
    return this;
  }

  public String getName() {
    return name;
  }

  public List<String> getColumns() {
    return columns;
  }

  public boolean isUnique() {
    return unique;
  }

  @Nullable
  public Predicate getWhere() {
    return where;
  }

  @Nullable
  public IndexMethod getMethod() {
    return method;
  }
}
