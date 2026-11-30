/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package io.github.openfeign.querydsl.sql.json;

import com.querydsl.core.JoinFlag;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Visitor;
import com.querydsl.core.types.dsl.BooleanPath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.ProjectableSQLQuery;
import java.io.Serial;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** {@code JsonTable} turns the elements of a JSON array into rows. It is immutable. */
@Deprecated
public final class JsonTable implements Expression<Object> {

  @Serial private static final long serialVersionUID = -2165238470153981613L;

  private static final Map<Class<?>, JsonOps> COLUMN_OPERATORS =
      Map.of(
          String.class, JsonOps.TABLE_COLUMN_STRING,
          Integer.class, JsonOps.TABLE_COLUMN_INTEGER,
          Long.class, JsonOps.TABLE_COLUMN_LONG,
          Double.class, JsonOps.TABLE_COLUMN_DOUBLE,
          BigDecimal.class, JsonOps.TABLE_COLUMN_DECIMAL,
          Boolean.class, JsonOps.TABLE_COLUMN_BOOLEAN);

  private final Expression<?> source;

  private final String arrayPath;

  private final Path<Object> alias;

  private final Map<String, Class<?>> columnTypes;

  private final List<Expression<?>> columns;

  private final Expression<Object> mixin;

  JsonTable(Expression<?> source, String arrayPath, String alias) {
    this(
        source,
        arrayPath,
        ExpressionUtils.path(Object.class, JsonPathLiterals.identifier(alias).toString()),
        Collections.emptyMap(),
        Collections.emptyList());
  }

  private JsonTable(
      Expression<?> source,
      String arrayPath,
      Path<Object> alias,
      Map<String, Class<?>> columnTypes,
      List<Expression<?>> columns) {
    this.source = source;
    this.arrayPath = arrayPath;
    this.alias = alias;
    this.columnTypes = columnTypes;
    this.columns = columns;
    this.mixin =
        columns.isEmpty()
            ? null
            : ExpressionUtils.operation(
                Object.class,
                JsonOps.TABLE,
                source,
                JsonPathLiterals.path(arrayPath + "[*]"),
                JsonPathLiterals.path(arrayPath),
                ExpressionUtils.list(Object.class, columns),
                alias);
  }

  /** {@code path} is relative to the element. {@code type} is String, a Number or Boolean. */
  public JsonTable column(String name, Class<?> type, String path) {
    var operator = COLUMN_OPERATORS.get(type);
    if (operator == null) {
      throw new IllegalArgumentException("Unsupported JSON_TABLE column type " + type.getName());
    }
    if (columnTypes.containsKey(name)) {
      throw new IllegalArgumentException("Duplicate JSON_TABLE column " + name);
    }
    var nameExpression = JsonPathLiterals.identifier(name);
    Map<String, Class<?>> newColumnTypes = new LinkedHashMap<>(columnTypes);
    newColumnTypes.put(name, type);
    List<Expression<?>> newColumns = new ArrayList<>(columns);
    newColumns.add(
        ExpressionUtils.operation(
            type,
            operator,
            ExpressionUtils.path(Object.class, nameExpression.toString()),
            JsonPathLiterals.path(path)));
    return new JsonTable(
        source,
        arrayPath,
        alias,
        Collections.unmodifiableMap(newColumnTypes),
        Collections.unmodifiableList(newColumns));
  }

  public StringPath getString(String name) {
    return Expressions.stringPath(alias, checkColumn(name, String.class));
  }

  public <N extends Number & Comparable<?>> NumberPath<N> getNumber(String name, Class<N> type) {
    return Expressions.numberPath(type, alias, checkColumn(name, type));
  }

  public BooleanPath getBoolean(String name) {
    return Expressions.booleanPath(alias, checkColumn(name, Boolean.class));
  }

  /** Joins this table laterally to the sources of {@code query}, CROSS APPLY on SQL Server */
  public <Q extends ProjectableSQLQuery<?, Q>> Q addTo(Q query) {
    var first = query.getMetadata().getJoins().isEmpty();
    query.from(this);
    if (!first) {
      query
          .getMetadata()
          .addJoinFlag(
              new JoinFlag(
                  ExpressionUtils.operation(Object.class, JsonOps.TABLE_JOIN),
                  JoinFlag.Position.OVERRIDE));
    }
    return query;
  }

  public Path<Object> getAlias() {
    return alias;
  }

  private String checkColumn(String name, Class<?> type) {
    var columnType = columnTypes.get(name);
    if (columnType == null) {
      throw new IllegalArgumentException("Unknown JSON_TABLE column " + name);
    }
    if (!columnType.equals(type)) {
      throw new IllegalArgumentException(
          "JSON_TABLE column " + name + " is a " + columnType.getSimpleName());
    }
    return name;
  }

  @Override
  public <R, C> R accept(Visitor<R, C> v, C context) {
    if (mixin == null) {
      throw new IllegalStateException("JSON_TABLE " + alias + " has no columns");
    }
    return mixin.accept(v, context);
  }

  @Override
  public Class<?> getType() {
    return Object.class;
  }

  @Override
  public boolean equals(Object o) {
    return o instanceof JsonTable other
        && source.equals(other.source)
        && arrayPath.equals(other.arrayPath)
        && alias.equals(other.alias)
        && columns.equals(other.columns);
  }

  @Override
  public int hashCode() {
    return alias.hashCode();
  }

  @Override
  public String toString() {
    return "json_table(" + source + ", " + arrayPath + ") " + alias;
  }
}
