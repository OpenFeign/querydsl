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

import com.querydsl.core.types.Expression;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** Options of a column declared on a {@link Table}; columns are nullable unless told otherwise. */
public final class ColumnSpec {

  private final String name;

  private String propertyName;

  private boolean notNull;

  private boolean identity;

  private boolean unique;

  @Nullable private DefaultValue defaultValue;

  private final Map<String, String> typeOverrides = new LinkedHashMap<>();

  ColumnSpec(String name) {
    this.name = name;
    this.propertyName = name;
  }

  /** Name of the query path, when it differs from the column name. */
  public ColumnSpec propertyName(String propertyName) {
    this.propertyName = propertyName;
    return this;
  }

  public ColumnSpec notNull() {
    notNull = true;
    return this;
  }

  /** Database-generated key; implies not null. */
  public ColumnSpec identity() {
    identity = true;
    return this;
  }

  public ColumnSpec unique() {
    unique = true;
    return this;
  }

  public ColumnSpec defaultValue(Serializable value) {
    defaultValue = new DefaultValue.Literal(value);
    return this;
  }

  public ColumnSpec defaultExpression(Expression<?> expression) {
    defaultValue = new DefaultValue.Expr(expression);
    return this;
  }

  public ColumnSpec defaultSql(String sql) {
    defaultValue = new DefaultValue.Sql(sql);
    return this;
  }

  /** Spell the column type verbatim for one dialect. */
  public ColumnSpec overrideTypeName(DdlDialect dialect, String typeName) {
    typeOverrides.put(dialect.getName(), typeName);
    return this;
  }

  String getPropertyName() {
    return propertyName;
  }

  boolean isNotNull() {
    return notNull || identity;
  }

  DeclaredColumn toDeclaration(ColumnType<?> type) {
    if (identity && defaultValue != null) {
      throw new IllegalArgumentException(
          "Column " + name + " cannot be an identity and have a default");
    }
    return new DeclaredColumn(type, identity, unique, defaultValue, typeOverrides);
  }
}
