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

import java.io.Serial;
import java.io.Serializable;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** The DDL facts of one column. */
public final class ColumnDefinition implements Serializable {

  @Serial private static final long serialVersionUID = -2398203416411432791L;

  private final String name;

  private final String property;

  private final ColumnType<?> type;

  private final boolean notNull;

  private final boolean identity;

  private final boolean unique;

  @Nullable private final DefaultValue defaultValue;

  private final Map<String, String> typeOverrides;

  ColumnDefinition(
      String name,
      String property,
      ColumnType<?> type,
      boolean notNull,
      boolean identity,
      boolean unique,
      @Nullable DefaultValue defaultValue,
      Map<String, String> typeOverrides) {
    this.name = name;
    this.property = property;
    this.type = type;
    this.notNull = notNull || identity;
    this.identity = identity;
    this.unique = unique;
    this.defaultValue = defaultValue;
    this.typeOverrides = Map.copyOf(typeOverrides);
  }

  public String getName() {
    return name;
  }

  public String getProperty() {
    return property;
  }

  public ColumnType<?> getType() {
    return type;
  }

  public boolean isNotNull() {
    return notNull;
  }

  public boolean isIdentity() {
    return identity;
  }

  public boolean isUnique() {
    return unique;
  }

  @Nullable
  public DefaultValue getDefaultValue() {
    return defaultValue;
  }

  /**
   * @throws UnsupportedDdlException if the type has no equivalent in the dialect
   */
  public String ddlType(DdlDialect dialect) {
    var override = typeOverrides.get(dialect.name());
    return override != null ? override : type.ddlType(dialect);
  }
}
