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

  private String property;

  private boolean notNull;

  private boolean identity;

  private boolean unique;

  @Nullable private DefaultValue defaultValue;

  private final Map<String, String> typeOverrides = new LinkedHashMap<>();

  ColumnSpec(String name) {
    this.name = name;
    this.property = name;
  }

  /** Name of the query path, when it differs from the column name. */
  public ColumnSpec property(String property) {
    this.property = property;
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
    defaultValue = DefaultValue.literal(value);
    return this;
  }

  public ColumnSpec defaultExpression(Expression<?> expression) {
    defaultValue = DefaultValue.expression(expression);
    return this;
  }

  public ColumnSpec defaultSql(String sql) {
    defaultValue = DefaultValue.sql(sql);
    return this;
  }

  /** Spell the column type verbatim for one dialect. */
  public ColumnSpec typeName(DdlDialect dialect, String typeName) {
    typeOverrides.put(dialect.name(), typeName);
    return this;
  }

  String getProperty() {
    return property;
  }

  boolean isNotNull() {
    return notNull || identity;
  }

  ColumnDefinition toDefinition(ColumnType<?> type) {
    if (identity && defaultValue != null) {
      throw new IllegalArgumentException(
          "Column " + name + " cannot be an identity and have a default");
    }
    return new ColumnDefinition(
        name, property, type, notNull, identity, unique, defaultValue, typeOverrides);
  }
}
