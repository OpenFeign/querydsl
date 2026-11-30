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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import java.util.ArrayList;
import java.util.List;

/** {@code JsonObjectBuilder} collects the members of a JSON object in insertion order */
@Deprecated
public final class JsonObjectBuilder {

  private final List<Expression<?>> entries = new ArrayList<>();

  JsonObjectBuilder() {}

  public JsonObjectBuilder put(String key, Expression<?> value) {
    entries.add(JsonExpressions.entry(ConstantImpl.create(key), value));
    return this;
  }

  public JsonObjectBuilder put(String key, Object value) {
    return put(key, ConstantImpl.create(value));
  }

  public JsonExpression build() {
    if (entries.isEmpty()) {
      throw new IllegalStateException("A JSON object needs at least one member");
    }
    return JsonExpressions.operation(JsonOps.OBJECT, ExpressionUtils.list(Object.class, entries));
  }
}
