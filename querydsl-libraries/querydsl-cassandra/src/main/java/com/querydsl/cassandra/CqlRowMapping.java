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
import com.datastax.oss.driver.api.core.data.CqlVector;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import java.util.function.Function;

final class CqlRowMapping {

  private CqlRowMapping() {}

  /** Maps rows to the projection, which must already be wrapped with FactoryExpressionUtils. */
  @SuppressWarnings("unchecked")
  static <T> Function<Row, T> createRowMapper(Expression<T> projection) {
    if (projection instanceof FactoryExpression<T> factory) {
      var args = factory.getArgs();
      return row -> {
        var values = new Object[args.size()];
        for (var i = 0; i < values.length; i++) {
          values[i] = readColumn(row, i, args.get(i).getType());
        }
        return factory.newInstance(values);
      };
    }
    return row -> (T) readColumn(row, 0, projection.getType());
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static Object readColumn(Row row, int columnIndex, Class<?> targetType) {
    var value = row.getObject(columnIndex);
    if (value instanceof String name && targetType.isEnum()) {
      return Enum.valueOf((Class) targetType, name);
    }
    if (value instanceof CqlVector<?> vector && targetType == float[].class) {
      var floats = new float[vector.size()];
      for (var i = 0; i < floats.length; i++) {
        floats[i] = ((Number) vector.get(i)).floatValue();
      }
      return floats;
    }
    return value;
  }
}
