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

  private final TableDeclaration declaration = new TableDeclaration();

  public Table(Class<? extends T> type, String variable, String schema, String table) {
    this(type, PathMetadataFactory.forVariable(variable), schema, table);
  }

  public Table(Class<? extends T> type, PathMetadata metadata, String schema, String table) {
    super(type, metadata, schema, table);
  }

  public TableDeclaration getDeclaration() {
    return declaration;
  }

  protected <P extends Path<?>> P column(String name, ColumnType<P> type) {
    return column(name, type, column -> {});
  }

  protected <P extends Path<?>> P column(
      String name, ColumnType<P> type, Consumer<ColumnSpec> configureColumn) {
    var columnSpec = new ColumnSpec(name);
    configureColumn.accept(columnSpec);
    var path = type.createPath(forProperty(columnSpec.getPropertyName()));
    var metadata =
        ColumnMetadata.named(name).ofType(type.getJdbcType()).withIndex(getColumns().size() + 1);
    if (columnSpec.isNotNull()) {
      metadata = metadata.notNull();
    }
    if (type.getSize() > 0) {
      metadata = metadata.withSize(type.getSize());
    }
    if (type.getDigits() > 0) {
      metadata = metadata.withDigits(type.getDigits());
    }
    addMetadata(path, metadata);
    declaration.addColumn(name, columnSpec.toDeclaration(type));
    return path;
  }

  protected NumberPath<Short> smallint(String name) {
    return column(name, ColumnTypes.smallint());
  }

  protected NumberPath<Short> smallint(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.smallint(), configureColumn);
  }

  protected NumberPath<Integer> integer(String name) {
    return column(name, ColumnTypes.integer());
  }

  protected NumberPath<Integer> integer(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.integer(), configureColumn);
  }

  protected NumberPath<Long> bigint(String name) {
    return column(name, ColumnTypes.bigint());
  }

  protected NumberPath<Long> bigint(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.bigint(), configureColumn);
  }

  protected NumberPath<BigDecimal> decimal(String name, int precision, int scale) {
    return column(name, ColumnTypes.decimal(precision, scale));
  }

  protected NumberPath<BigDecimal> decimal(
      String name, int precision, int scale, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.decimal(precision, scale), configureColumn);
  }

  protected NumberPath<Float> real(String name) {
    return column(name, ColumnTypes.real());
  }

  protected NumberPath<Float> real(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.real(), configureColumn);
  }

  protected NumberPath<Double> doublePrecision(String name) {
    return column(name, ColumnTypes.doublePrecision());
  }

  protected NumberPath<Double> doublePrecision(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.doublePrecision(), configureColumn);
  }

  protected BooleanPath bool(String name) {
    return column(name, ColumnTypes.bool());
  }

  protected BooleanPath bool(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.bool(), configureColumn);
  }

  protected StringPath character(String name, int length) {
    return column(name, ColumnTypes.character(length));
  }

  protected StringPath character(String name, int length, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.character(length), configureColumn);
  }

  protected StringPath varchar(String name, int length) {
    return column(name, ColumnTypes.varchar(length));
  }

  protected StringPath varchar(String name, int length, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.varchar(length), configureColumn);
  }

  protected StringPath text(String name) {
    return column(name, ColumnTypes.text());
  }

  protected StringPath text(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.text(), configureColumn);
  }

  protected DatePath<LocalDate> date(String name) {
    return column(name, ColumnTypes.date());
  }

  protected DatePath<LocalDate> date(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.date(), configureColumn);
  }

  protected TimePath<LocalTime> time(String name) {
    return column(name, ColumnTypes.time());
  }

  protected TimePath<LocalTime> time(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.time(), configureColumn);
  }

  protected DateTimePath<LocalDateTime> timestamp(String name) {
    return column(name, ColumnTypes.timestamp());
  }

  protected DateTimePath<LocalDateTime> timestamp(
      String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.timestamp(), configureColumn);
  }

  protected DateTimePath<OffsetDateTime> timestampWithTimeZone(String name) {
    return column(name, ColumnTypes.timestampWithTimeZone());
  }

  protected DateTimePath<OffsetDateTime> timestampWithTimeZone(
      String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.timestampWithTimeZone(), configureColumn);
  }

  protected ComparablePath<UUID> uuid(String name) {
    return column(name, ColumnTypes.uuid());
  }

  protected ComparablePath<UUID> uuid(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.uuid(), configureColumn);
  }

  protected SimplePath<byte[]> bytes(String name) {
    return column(name, ColumnTypes.bytes());
  }

  protected SimplePath<byte[]> bytes(String name, Consumer<ColumnSpec> configureColumn) {
    return column(name, ColumnTypes.bytes(), configureColumn);
  }

  /** Key columns become not null in their metadata as well as in the DDL. */
  protected PrimaryKey<T> primaryKey(String name, Path<?>... columns) {
    declaration.setPrimaryKeyName(name);
    for (Path<?> column : columns) {
      addMetadata(column, resolveMetadata(column).notNull());
    }
    return createPrimaryKey(columns);
  }

  /**
   * @param targetTableClass table class with a public static instance or a public {@code (String)}
   *     constructor
   * @param targetProperty property name of the referenced path on {@code targetTableClass}
   */
  protected <F> ForeignKey<F> foreignKey(
      String name,
      Path<?> column,
      Class<? extends RelationalPath<F>> targetTableClass,
      String targetProperty) {
    return foreignKey(
        name, List.of(column), targetTableClass, List.of(targetProperty), foreignKey -> {});
  }

  protected <F> ForeignKey<F> foreignKey(
      String name,
      Path<?> column,
      Class<? extends RelationalPath<F>> targetTableClass,
      String targetProperty,
      Consumer<ForeignKeySpec> configureForeignKey) {
    return foreignKey(
        name, List.of(column), targetTableClass, List.of(targetProperty), configureForeignKey);
  }

  protected <F> ForeignKey<F> foreignKey(
      String name,
      List<? extends Path<?>> columns,
      Class<? extends RelationalPath<F>> targetTableClass,
      List<String> targetProperties,
      Consumer<ForeignKeySpec> configureForeignKey) {
    var foreignKeySpec = new ForeignKeySpec();
    configureForeignKey.accept(foreignKeySpec);
    declaration.addForeignKey(
        new DeclaredForeignKey(
            name,
            resolveColumnNames(columns),
            targetTableClass,
            targetProperties,
            foreignKeySpec.getOnDelete(),
            foreignKeySpec.getOnUpdate()));
    return createForeignKey(columns, targetProperties);
  }

  protected void index(String name, Path<?>... columns) {
    index(name, List.of(columns), index -> {});
  }

  protected void uniqueIndex(String name, Path<?>... columns) {
    index(name, List.of(columns), IndexSpec::unique);
  }

  protected void index(
      String name, List<? extends Path<?>> columns, Consumer<IndexSpec> configureIndex) {
    var indexSpec = new IndexSpec();
    configureIndex.accept(indexSpec);
    declaration.addIndex(indexSpec.toDeclaration(name, resolveColumnNames(columns)));
  }

  protected void check(String name, Predicate condition) {
    declaration.addCheck(new DeclaredCheck.Condition(name, condition));
  }

  protected void checkSql(String name, String conditionSql) {
    declaration.addCheck(new DeclaredCheck.Raw(name, conditionSql));
  }

  private ColumnMetadata resolveMetadata(Path<?> column) {
    var metadata = getMetadata(column);
    if (metadata == null) {
      throw new IllegalArgumentException(
          column + " is not a column of " + getSchemaAndTable().getTable());
    }
    return metadata;
  }

  private List<String> resolveColumnNames(List<? extends Path<?>> columns) {
    List<String> names = new ArrayList<>(columns.size());
    for (Path<?> column : columns) {
      names.add(resolveMetadata(column).getName());
    }
    return names;
  }
}
