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

import com.datastax.oss.driver.api.core.cql.Row;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.FactoryExpressionUtils;
import java.util.function.Function;

final class CqlRows {

  private CqlRows() {}

  @SuppressWarnings("unchecked")
  static <T> Function<Row, T> mapper(Expression<T> projection) {
    if (projection instanceof FactoryExpression<T> factory) {
      var wrapped = FactoryExpressionUtils.wrap(factory);
      var args = wrapped.getArgs();
      return row -> {
        var values = new Object[args.size()];
        for (var i = 0; i < values.length; i++) {
          values[i] = read(row, i, args.get(i).getType());
        }
        return wrapped.newInstance(values);
      };
    }
    return row -> (T) read(row, 0, projection.getType());
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static Object read(Row row, int index, Class<?> type) {
    var value = row.getObject(index);
    if (value instanceof String name && type.isEnum()) {
      return Enum.valueOf((Class) type, name);
    }
    return value;
  }

  static Object bind(Object value) {
    return value instanceof Enum<?> e ? e.name() : value;
  }
}
