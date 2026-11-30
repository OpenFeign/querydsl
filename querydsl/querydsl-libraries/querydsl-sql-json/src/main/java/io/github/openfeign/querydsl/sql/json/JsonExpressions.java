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

import com.fasterxml.jackson.databind.JsonNode;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import java.util.Arrays;

/** {@code JsonExpressions} is a factory for JSON expressions */
@Deprecated
public final class JsonExpressions {

  private JsonExpressions() {}

  /** Treat {@code expression}, such as a text column or a {@link JsonEntity}, as JSON */
  @SuppressWarnings("unchecked")
  public static JsonExpression json(Expression<?> expression) {
    if (expression instanceof JsonExpression jsonExpression) {
      return jsonExpression;
    } else if (JsonNode.class.isAssignableFrom(expression.getType())) {
      return new JsonOperation((Expression<JsonNode>) expression);
    } else {
      return new JsonOperation(ExpressionUtils.template(JsonNode.class, "{0}", expression));
    }
  }

  public static JsonObjectBuilder jsonObject() {
    return new JsonObjectBuilder();
  }

  public static JsonExpression jsonArray(Expression<?>... values) {
    if (values.length == 0) {
      throw new IllegalArgumentException("A JSON array needs at least one value");
    }
    return operation(JsonOps.ARRAY, ExpressionUtils.list(Object.class, Arrays.asList(values)));
  }

  public static JsonExpression jsonArrayAgg(Expression<?> value) {
    return operation(JsonOps.ARRAY_AGG, value);
  }

  public static JsonExpression jsonObjectAgg(Expression<String> key, Expression<?> value) {
    return operation(JsonOps.OBJECT_AGG, entry(key, value));
  }

  /** One row per element of the JSON array at {@code arrayPath} in {@code source} */
  public static JsonTable jsonTable(Expression<?> source, String arrayPath, String alias) {
    return new JsonTable(source, arrayPath, alias);
  }

  static Expression<Object> entry(Expression<String> key, Expression<?> value) {
    return ExpressionUtils.operation(Object.class, JsonOps.ENTRY, key, value);
  }

  static JsonExpression operation(JsonOps operator, Expression<?>... args) {
    return json(ExpressionUtils.operation(JsonNode.class, operator, args));
  }
}
