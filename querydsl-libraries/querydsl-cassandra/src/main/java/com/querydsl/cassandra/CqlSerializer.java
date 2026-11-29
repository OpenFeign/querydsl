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
package com.querydsl.cassandra;

import com.querydsl.core.support.SerializerBase;
import com.querydsl.core.types.Constant;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.SubQueryExpression;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Serializes Cassandra statements to CQL with positional bind markers. Operators without a CQL
 * equivalent fail with an {@link UnsupportedOperationException}.
 */
public class CqlSerializer extends SerializerBase<CqlSerializer> {

  private final CqlTemplates templates;

  private final CqlEntityPathBase<?> entity;

  private boolean inCondition;

  public CqlSerializer(CqlTemplates templates, CqlEntityPathBase<?> entity) {
    super(templates);
    this.templates = templates;
    this.entity = entity;
  }

  void serializeSelect(
      Expression<?> projection,
      @Nullable Predicate where,
      List<Path<?>> groupBy,
      List<OrderSpecifier<?>> orderBy,
      @Nullable Long perPartitionLimit,
      @Nullable Long limit,
      boolean allowFiltering) {
    append("select ").handle(projection).append(" from ");
    table();
    where(where);
    if (!groupBy.isEmpty()) {
      append(" group by ").handle(", ", groupBy);
    }
    var first = true;
    for (OrderSpecifier<?> order : orderBy) {
      if (order.getNullHandling() != OrderSpecifier.NullHandling.Default) {
        throw new UnsupportedOperationException("CQL does not support NULLS FIRST/LAST: " + order);
      }
      append(first ? " order by " : ", ").handle(order.getTarget());
      append(order.isAscending() ? " asc" : " desc");
      first = false;
    }
    if (perPartitionLimit != null) {
      append(" per partition limit ").append(perPartitionLimit.toString());
    }
    if (limit != null) {
      append(" limit ").append(limit.toString());
    }
    if (allowFiltering) {
      append(" allow filtering");
    }
  }

  void serializeInsert(
      Map<Path<?>, Object> values,
      boolean ifNotExists,
      @Nullable Integer ttl,
      @Nullable Long timestamp) {
    append("insert into ");
    table();
    append(" (").handle(", ", List.copyOf(values.keySet())).append(") values (");
    var first = true;
    for (Object value : values.values()) {
      append(first ? "" : ", ");
      bind(value);
      first = false;
    }
    append(")");
    if (ifNotExists) {
      append(" if not exists");
    }
    using(ttl, timestamp);
  }

  void serializeUpdate(
      Map<Path<?>, Object> assignments,
      @Nullable Predicate where,
      boolean ifExists,
      @Nullable Predicate condition,
      @Nullable Integer ttl,
      @Nullable Long timestamp) {
    append("update ");
    table();
    using(ttl, timestamp);
    var first = true;
    for (Map.Entry<Path<?>, Object> assignment : assignments.entrySet()) {
      append(first ? " set " : ", ").handle(assignment.getKey()).append(" = ");
      bind(assignment.getValue());
      first = false;
    }
    where(where);
    conditions(ifExists, condition);
  }

  void serializeDelete(
      List<Path<?>> columns,
      @Nullable Predicate where,
      boolean ifExists,
      @Nullable Predicate condition,
      @Nullable Long timestamp) {
    append("delete");
    if (!columns.isEmpty()) {
      append(" ").handle(", ", columns);
    }
    append(" from ");
    table();
    using(null, timestamp);
    where(where);
    conditions(ifExists, condition);
  }

  private void table() {
    entity.getKeyspace().ifPresent(keyspace -> append(keyspace.asCql(true)).append("."));
    append(entity.getTableName().asCql(true));
  }

  private void where(@Nullable Predicate where) {
    if (where != null) {
      append(" where ").handle(where);
    }
  }

  private void using(@Nullable Integer ttl, @Nullable Long timestamp) {
    if (ttl != null) {
      append(" using ttl ").append(ttl.toString());
    }
    if (timestamp != null) {
      append(ttl != null ? " and timestamp " : " using timestamp ").append(timestamp.toString());
    }
  }

  private void conditions(boolean ifExists, @Nullable Predicate condition) {
    if (ifExists) {
      append(" if exists");
    } else if (condition != null) {
      inCondition = true;
      append(" if ").handle(condition);
      inCondition = false;
    }
  }

  private void bind(@Nullable Object value) {
    visitConstant(value);
  }

  @Override
  protected void serializeConstant(int parameterIndex, String constantLabel) {
    append("?");
  }

  @Override
  protected void visitOperation(
      Class<?> type, Operator operator, List<? extends Expression<?>> args) {
    if (!templates.isSupported(operator) && !(inCondition && operator == Ops.NE)) {
      throw new UnsupportedOperationException(
          "CQL does not support the %s operator".formatted(operator));
    }
    if (operator == Ops.IN && args.get(1) instanceof Path<?>) {
      handle(args.get(1)).append(" contains ").handle(args.get(0));
    } else if (operator == Ops.IN
        && args.get(1) instanceof Constant<?> constant
        && constant.getConstant() instanceof Collection<?> values) {
      handle(args.get(0)).append(" in (");
      var first = true;
      for (Object value : values) {
        append(first ? "" : ", ");
        visitConstant(value);
        first = false;
      }
      append(")");
    } else {
      super.visitOperation(type, operator, args);
    }
  }

  @Override
  public Void visit(SubQueryExpression<?> query, Void context) {
    throw new UnsupportedOperationException("CQL does not support subqueries");
  }

  @Override
  public Void visit(Path<?> path, Void context) {
    if (path.equals(entity)) {
      handle(entity.projection());
      return null;
    }
    var column =
        entity
            .getColumnMetadata(path)
            .orElseThrow(
                () ->
                    new IllegalArgumentException(
                        "%s is not a column of %s".formatted(path, entity.getTableName())));
    append(column.name().asCql(true));
    return null;
  }
}
