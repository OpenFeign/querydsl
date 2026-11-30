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
import com.querydsl.core.types.PathMetadataFactory;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.BooleanPath;
import com.querydsl.core.types.dsl.ComparablePath;
import com.querydsl.core.types.dsl.DatePath;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.SimplePath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.core.types.dsl.TimePath;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.RelationalPathBase;
import java.io.Serial;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A table declared in code: both the query type and the source of its DDL.
 *
 * @param <T> row type for {@code selectFrom(table).fetch()}, e.g. a record whose components follow
 *     the column declaration order
 */
public class Table<T> extends RelationalPathBase<T> {

  @Serial private static final long serialVersionUID = 2462457418938227305L;

  private final TableDefinition definition = new TableDefinition();

  private int columnCount;

  public Table(Class<? extends T> type, String variable, String schema, String table) {
    this(type, PathMetadataFactory.forVariable(variable), schema, table);
  }

  public Table(Class<? extends T> type, PathMetadata metadata, String schema, String table) {
    super(type, metadata, schema, table);
  }

  public TableDefinition getDefinition() {
    return definition;
  }

  protected <P extends Path<?>> P column(String name, ColumnType<P> type) {
    return column(name, type, spec -> {});
  }

  protected <P extends Path<?>> P column(
      String name, ColumnType<P> type, Consumer<ColumnSpec> spec) {
    var columnSpec = new ColumnSpec(name);
    spec.accept(columnSpec);
    var path = type.createPath(forProperty(columnSpec.getProperty()));
    var metadata = ColumnMetadata.named(name).ofType(type.jdbcType()).withIndex(++columnCount);
    if (columnSpec.isNotNull()) {
      metadata = metadata.notNull();
    }
    if (type.size() > 0) {
      metadata = metadata.withSize(type.size());
    }
    if (type.digits() > 0) {
      metadata = metadata.withDigits(type.digits());
    }
    addMetadata(path, metadata);
    definition.addColumn(columnSpec.toDefinition(type));
    return path;
  }

  protected NumberPath<Short> smallint(String name) {
    return column(name, ColumnTypes.smallint());
  }

  protected NumberPath<Short> smallint(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.smallint(), spec);
  }

  protected NumberPath<Integer> integer(String name) {
    return column(name, ColumnTypes.integer());
  }

  protected NumberPath<Integer> integer(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.integer(), spec);
  }

  protected NumberPath<Long> bigint(String name) {
    return column(name, ColumnTypes.bigint());
  }

  protected NumberPath<Long> bigint(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.bigint(), spec);
  }

  protected NumberPath<BigDecimal> decimal(String name, int precision, int scale) {
    return column(name, ColumnTypes.decimal(precision, scale));
  }

  protected NumberPath<BigDecimal> decimal(
      String name, int precision, int scale, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.decimal(precision, scale), spec);
  }

  protected NumberPath<Float> real(String name) {
    return column(name, ColumnTypes.real());
  }

  protected NumberPath<Float> real(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.real(), spec);
  }

  protected NumberPath<Double> doublePrecision(String name) {
    return column(name, ColumnTypes.doublePrecision());
  }

  protected NumberPath<Double> doublePrecision(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.doublePrecision(), spec);
  }

  protected BooleanPath bool(String name) {
    return column(name, ColumnTypes.bool());
  }

  protected BooleanPath bool(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.bool(), spec);
  }

  protected StringPath character(String name, int length) {
    return column(name, ColumnTypes.character(length));
  }

  protected StringPath character(String name, int length, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.character(length), spec);
  }

  protected StringPath varchar(String name, int length) {
    return column(name, ColumnTypes.varchar(length));
  }

  protected StringPath varchar(String name, int length, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.varchar(length), spec);
  }

  protected StringPath text(String name) {
    return column(name, ColumnTypes.text());
  }

  protected StringPath text(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.text(), spec);
  }

  protected DatePath<LocalDate> date(String name) {
    return column(name, ColumnTypes.date());
  }

  protected DatePath<LocalDate> date(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.date(), spec);
  }

  protected TimePath<LocalTime> time(String name) {
    return column(name, ColumnTypes.time());
  }

  protected TimePath<LocalTime> time(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.time(), spec);
  }

  protected DateTimePath<LocalDateTime> timestamp(String name) {
    return column(name, ColumnTypes.timestamp());
  }

  protected DateTimePath<LocalDateTime> timestamp(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.timestamp(), spec);
  }

  protected DateTimePath<OffsetDateTime> timestampWithTimeZone(String name) {
    return column(name, ColumnTypes.timestampWithTimeZone());
  }

  protected DateTimePath<OffsetDateTime> timestampWithTimeZone(
      String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.timestampWithTimeZone(), spec);
  }

  protected ComparablePath<UUID> uuid(String name) {
    return column(name, ColumnTypes.uuid());
  }

  protected ComparablePath<UUID> uuid(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.uuid(), spec);
  }

  protected SimplePath<byte[]> bytes(String name) {
    return column(name, ColumnTypes.bytes());
  }

  protected SimplePath<byte[]> bytes(String name, Consumer<ColumnSpec> spec) {
    return column(name, ColumnTypes.bytes(), spec);
  }

  protected PrimaryKey<T> primaryKey(String name, Path<?>... columns) {
    definition.setPrimaryKeyName(name);
    return createPrimaryKey(columns);
  }

  /**
   * @param target table class with a public static instance or a public {@code (String)}
   *     constructor
   * @param targetProperty property name of the referenced path on {@code target}
   */
  protected <F> ForeignKey<F> foreignKey(
      String name,
      Path<?> column,
      Class<? extends RelationalPath<F>> target,
      String targetProperty) {
    return foreignKey(name, List.of(column), target, List.of(targetProperty), spec -> {});
  }

  protected <F> ForeignKey<F> foreignKey(
      String name,
      Path<?> column,
      Class<? extends RelationalPath<F>> target,
      String targetProperty,
      Consumer<ForeignKeySpec> spec) {
    return foreignKey(name, List.of(column), target, List.of(targetProperty), spec);
  }

  protected <F> ForeignKey<F> foreignKey(
      String name,
      List<? extends Path<?>> columns,
      Class<? extends RelationalPath<F>> target,
      List<String> targetProperties,
      Consumer<ForeignKeySpec> spec) {
    var foreignKeySpec = new ForeignKeySpec();
    spec.accept(foreignKeySpec);
    definition.addForeignKey(
        new ForeignKeyDefinition(
            name,
            columnNames(columns),
            target,
            targetProperties,
            foreignKeySpec.getOnDelete(),
            foreignKeySpec.getOnUpdate()));
    return createForeignKey(columns, targetProperties);
  }

  protected IndexDefinition index(String name, Path<?>... columns) {
    var index = new IndexDefinition(name, columnNames(List.of(columns)), false);
    definition.addIndex(index);
    return index;
  }

  protected IndexDefinition uniqueIndex(String name, Path<?>... columns) {
    return index(name, columns).unique();
  }

  protected void check(String name, Predicate condition) {
    definition.addCheck(new CheckDefinition(name, condition, null));
  }

  protected void checkSql(String name, String sql) {
    definition.addCheck(new CheckDefinition(name, null, sql));
  }

  private List<String> columnNames(List<? extends Path<?>> columns) {
    List<String> names = new ArrayList<>(columns.size());
    for (Path<?> column : columns) {
      var metadata = getMetadata(column);
      if (metadata == null) {
        throw new IllegalArgumentException(
            column + " is not a column of " + getSchemaAndTable().getTable());
      }
      names.add(metadata.getName());
    }
    return names;
  }
}
