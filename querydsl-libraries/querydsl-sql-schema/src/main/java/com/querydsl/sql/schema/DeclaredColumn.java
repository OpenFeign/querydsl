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

import java.io.Serializable;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * The DDL facts of a column that its {@code ColumnMetadata} doesn't carry. Type overrides are keyed
 * by {@link DdlDialect#getName()}.
 */
public record DeclaredColumn(
    ColumnType<?> type,
    boolean identity,
    boolean unique,
    @Nullable DefaultValue defaultValue,
    Map<String, String> typeOverrides)
    implements Serializable {

  public DeclaredColumn {
    typeOverrides = Map.copyOf(typeOverrides);
  }

  static DeclaredColumn of(ColumnType<?> type) {
    return new DeclaredColumn(type, false, false, null, Map.of());
  }

  /**
   * @throws UnsupportedDdlException if the type has no equivalent in the dialect
   */
  public String getDdlType(DdlDialect dialect) {
    var override = typeOverrides.get(dialect.getName());
    return override != null ? override : type.getDdlTypeName(dialect);
  }
}
