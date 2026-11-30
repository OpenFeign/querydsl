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

import com.querydsl.cassandra.CqlIfClause.Kind;
import com.querydsl.core.support.SerializerBase;
import com.querydsl.core.types.Constant;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.SubQueryExpression;
import com.querydsl.vector.VectorOps;
import java.util.Collection;
import java.util.List;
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

  void appendTableName() {
    entity.getKeyspace().ifPresent(keyspace -> append(keyspace.asCql(true)).append("."));
    append(entity.getTableName().asCql(true));
  }

  void appendWhereClause(@Nullable Predicate whereCondition) {
    if (whereCondition != null) {
      append(" where ").handle(whereCondition);
    }
  }

  void appendUsingClause(@Nullable Integer ttl, @Nullable Long timestamp) {
    if (ttl != null) {
      append(" using ttl ").append(ttl.toString());
    }
    if (timestamp != null) {
      append(ttl != null ? " and timestamp " : " using timestamp ").append(timestamp.toString());
    }
  }

  void appendIfClause(@Nullable CqlIfClause ifClause) {
    if (ifClause == null) {
      return;
    }
    if (ifClause.kind() == Kind.EXISTS) {
      append(" if exists");
    } else if (ifClause.kind() == Kind.NOT_EXISTS) {
      append(" if not exists");
    } else {
      inCondition = true;
      try {
        append(" if ").handle(ExpressionUtils.allOf(ifClause.conditions()));
      } finally {
        inCondition = false;
      }
    }
  }

  @Override
  protected void serializeConstant(int parameterIndex, String constantLabel) {
    append("?");
  }

  @Override
  protected void visitOperation(
      Class<?> type, Operator operator, List<? extends Expression<?>> args) {
    if (operator instanceof VectorOps) {
      throw new UnsupportedOperationException(
          ("CQL has no %s function. Use CassandraQuery.orderByAnnOf for nearest neighbours and"
                  + " CqlVectorExpressions for similarity scores")
              .formatted(operator));
    }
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
  public Void visit(ParamExpression<?> param, Void context) {
    throw new UnsupportedOperationException(
        "Cassandra statements are not prepared, so Param expressions cannot be bound: " + param);
  }

  @Override
  public Void visit(SubQueryExpression<?> query, Void context) {
    throw new UnsupportedOperationException("CQL does not support subqueries");
  }

  @Override
  public Void visit(Path<?> path, Void context) {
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
