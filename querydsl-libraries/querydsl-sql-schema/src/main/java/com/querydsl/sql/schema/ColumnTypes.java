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
import com.querydsl.core.types.dsl.BooleanPath;
import com.querydsl.core.types.dsl.ComparablePath;
import com.querydsl.core.types.dsl.DatePath;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.SimplePath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.core.types.dsl.TimePath;
import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Portable column types, rendered by each {@link DdlDialect}. */
public final class ColumnTypes {

  private ColumnTypes() {}

  public static ColumnType<NumberPath<Short>> smallint() {
    return unsizedColumnType(PortableSqlType.SMALLINT, Short.class, Types.SMALLINT);
  }

  public static ColumnType<NumberPath<Integer>> integer() {
    return unsizedColumnType(PortableSqlType.INTEGER, Integer.class, Types.INTEGER);
  }

  public static ColumnType<NumberPath<Long>> bigint() {
    return unsizedColumnType(PortableSqlType.BIGINT, Long.class, Types.BIGINT);
  }

  public static ColumnType<NumberPath<BigDecimal>> decimal(int precision, int scale) {
    return new StandardColumnType<>(
        PortableSqlType.DECIMAL, BigDecimal.class, Types.DECIMAL, precision, scale);
  }

  public static ColumnType<NumberPath<Float>> real() {
    return unsizedColumnType(PortableSqlType.REAL, Float.class, Types.REAL);
  }

  public static ColumnType<NumberPath<Double>> doublePrecision() {
    return unsizedColumnType(PortableSqlType.DOUBLE, Double.class, Types.DOUBLE);
  }

  public static ColumnType<BooleanPath> bool() {
    return unsizedColumnType(PortableSqlType.BOOLEAN, Boolean.class, Types.BOOLEAN);
  }

  public static ColumnType<StringPath> character(int length) {
    return new StandardColumnType<>(PortableSqlType.CHAR, String.class, Types.CHAR, length, 0);
  }

  public static ColumnType<StringPath> varchar(int length) {
    return new StandardColumnType<>(
        PortableSqlType.VARCHAR, String.class, Types.VARCHAR, length, 0);
  }

  public static ColumnType<StringPath> text() {
    return unsizedColumnType(PortableSqlType.TEXT, String.class, Types.LONGVARCHAR);
  }

  public static ColumnType<DatePath<LocalDate>> date() {
    return unsizedColumnType(PortableSqlType.DATE, LocalDate.class, Types.DATE);
  }

  public static ColumnType<TimePath<LocalTime>> time() {
    return unsizedColumnType(PortableSqlType.TIME, LocalTime.class, Types.TIME);
  }

  public static ColumnType<DateTimePath<LocalDateTime>> timestamp() {
    return unsizedColumnType(PortableSqlType.TIMESTAMP, LocalDateTime.class, Types.TIMESTAMP);
  }

  public static ColumnType<DateTimePath<OffsetDateTime>> timestampWithTimeZone() {
    return unsizedColumnType(
        PortableSqlType.TIMESTAMP_WITH_TIME_ZONE,
        OffsetDateTime.class,
        Types.TIMESTAMP_WITH_TIMEZONE);
  }

  public static ColumnType<ComparablePath<UUID>> uuid() {
    return unsizedColumnType(PortableSqlType.UUID, UUID.class, Types.OTHER);
  }

  public static ColumnType<SimplePath<byte[]>> bytes() {
    return unsizedColumnType(PortableSqlType.BYTES, byte[].class, Types.VARBINARY);
  }

  /** A type spelled verbatim on every dialect, for types without a portable or module mapping. */
  public static <T> ColumnType<SimplePath<T>> vendor(String typeName, Class<T> javaType) {
    return new VendorColumnType<>(typeName, javaType);
  }

  private static <P extends Path<?>> ColumnType<P> unsizedColumnType(
      PortableSqlType portableType, Class<?> javaType, int jdbcType) {
    return new StandardColumnType<>(portableType, javaType, jdbcType, 0, 0);
  }
}
