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
package com.querydsl.sql;

import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathImpl;
import com.querydsl.sql.types.Type;
import java.util.Set;
import java.util.function.Predicate;

/** A type for matching columns and for the unmatched constants of its operators only. */
@Deprecated
final class ColumnTypeBinding {

  private final Type<?> type;

  private final Predicate<Path<?>> columnFilter;

  private final Set<Operator> operators;

  private final OperatorConstant constantPath = new OperatorConstant(this);

  ColumnTypeBinding(Type<?> type, Predicate<Path<?>> columnFilter, Set<Operator> operators) {
    this.type = type;
    this.columnFilter = columnFilter;
    this.operators = Set.copyOf(operators);
  }

  Type<?> getType() {
    return type;
  }

  Set<Operator> getOperators() {
    return operators;
  }

  OperatorConstant getConstantPath() {
    return constantPath;
  }

  boolean appliesTo(Path<?> path, Class<?> javaClass) {
    return type.getReturnedClass().isAssignableFrom(javaClass)
        && (path instanceof OperatorConstant constant
            ? constant.binding == this
            : columnFilter.test(findDeclaredColumnOrSelf(path)));
  }

  private static Path<?> findDeclaredColumnOrSelf(Path<?> path) {
    if (path.getMetadata().getParent() instanceof RelationalPath<?> table) {
      for (Path<?> column : table.getColumns()) {
        if (column.getMetadata().equals(path.getMetadata())) {
          return column;
        }
      }
    }
    return path;
  }

  /** Stands in for the column of a constant that is an argument of one of the operators. */
  static final class OperatorConstant extends PathImpl<Object> {

    private static final long serialVersionUID = 3189260472591032214L;

    private final transient ColumnTypeBinding binding;

    private OperatorConstant(ColumnTypeBinding binding) {
      super(Object.class, "operatorConstant");
      this.binding = binding;
    }
  }
}
