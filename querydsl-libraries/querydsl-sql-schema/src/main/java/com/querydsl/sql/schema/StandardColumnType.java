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

import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.dsl.Expressions;
import java.io.Serial;

final class StandardColumnType<P extends Path<?>> implements ColumnType<P> {

  @Serial private static final long serialVersionUID = -4430786016858937465L;

  private final StandardType type;

  private final Class<?> javaType;

  private final int jdbcType;

  private final int size;

  private final int digits;

  StandardColumnType(StandardType type, Class<?> javaType, int jdbcType, int size, int digits) {
    this.type = type;
    this.javaType = javaType;
    this.jdbcType = jdbcType;
    this.size = size;
    this.digits = digits;
  }

  StandardType type() {
    return type;
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  @Override
  public P createPath(PathMetadata metadata) {
    Class raw = javaType;
    Path<?> path =
        switch (type) {
          case SMALLINT, INTEGER, BIGINT, DECIMAL, REAL, DOUBLE ->
              Expressions.numberPath(raw, metadata);
          case BOOLEAN -> Expressions.booleanPath(metadata);
          case CHAR, VARCHAR, TEXT -> Expressions.stringPath(metadata);
          case DATE -> Expressions.datePath(raw, metadata);
          case TIME -> Expressions.timePath(raw, metadata);
          case TIMESTAMP, TIMESTAMP_WITH_TIME_ZONE -> Expressions.dateTimePath(raw, metadata);
          case UUID -> Expressions.comparablePath(raw, metadata);
          case BYTES -> Expressions.simplePath(raw, metadata);
        };
    return (P) path;
  }

  @Override
  public int jdbcType() {
    return jdbcType;
  }

  @Override
  public int size() {
    return size;
  }

  @Override
  public int digits() {
    return digits;
  }

  @Override
  public String ddlType(DdlDialect dialect) {
    return dialect.typeName(type, size, digits);
  }
}
