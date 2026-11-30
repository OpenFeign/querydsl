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

import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Path;
import com.querydsl.sql.types.Type;
import java.util.Set;
import java.util.function.Predicate;

/** A type for matching columns and for the unmatched constants of its operators only. */
@Deprecated
public final class ColumnType {

  private final Type<?> type;

  private final Predicate<Path<?>> columns;

  private final Set<Operator> operators;

  private final Path<?> operatorConstants;

  public ColumnType(Type<?> type, Predicate<Path<?>> columns, Set<Operator> operators) {
    this.type = type;
    this.columns = columns;
    this.operators = Set.copyOf(operators);
    this.operatorConstants = ExpressionUtils.path(type.getReturnedClass(), "constant");
  }

  public Type<?> type() {
    return type;
  }

  public boolean appliesTo(Path<?> path, Class<?> javaClass) {
    return type.getReturnedClass().isAssignableFrom(javaClass)
        && (path == operatorConstants || columns.test(declared(path)));
  }

  Path<?> operatorConstantsOf(Operator operator) {
    return operators.contains(operator) ? operatorConstants : null;
  }

  private static Path<?> declared(Path<?> path) {
    if (path.getMetadata().getParent() instanceof RelationalPath<?> table) {
      for (Path<?> column : table.getColumns()) {
        if (column.getMetadata().equals(path.getMetadata())) {
          return column;
        }
      }
    }
    return path;
  }
}
