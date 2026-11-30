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
import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.SimpleExpression;
import com.querydsl.core.types.dsl.StringExpression;

/** {@code JsonExpression} is a JSON document. Paths use the SQL/JSON syntax, like {@code $.a[0]} */
@Deprecated
public abstract class JsonExpression extends SimpleExpression<JsonNode> {

  private static final long serialVersionUID = 6157461739658201857L;

  public JsonExpression(Expression<JsonNode> mixin) {
    super(mixin);
  }

  public JsonExpression get(String key) {
    return json(JsonOps.GET_KEY, ConstantImpl.create(key), JsonPathLiterals.key(key));
  }

  public JsonExpression get(int index) {
    return json(JsonOps.GET_INDEX, ConstantImpl.create(index), JsonPathLiterals.index(index));
  }

  public JsonExpression path(String path) {
    return json(JsonOps.GET_PATH, JsonPathLiterals.path(path));
  }

  public StringExpression getText(String key) {
    return Expressions.stringOperation(
        JsonOps.GET_KEY_TEXT, mixin, ConstantImpl.create(key), JsonPathLiterals.key(key));
  }

  public StringExpression getText(int index) {
    return Expressions.stringOperation(
        JsonOps.GET_INDEX_TEXT, mixin, ConstantImpl.create(index), JsonPathLiterals.index(index));
  }

  public StringExpression pathText(String path) {
    return Expressions.stringOperation(JsonOps.GET_PATH_TEXT, mixin, JsonPathLiterals.path(path));
  }

  /** Whether this document contains the given JSON document, like {@code @>} */
  public BooleanExpression contains(String json) {
    return contains(ConstantImpl.create(json));
  }

  public BooleanExpression contains(Expression<?> json) {
    return Expressions.booleanOperation(JsonOps.CONTAINS, mixin, json);
  }

  public BooleanExpression hasKey(String key) {
    return Expressions.booleanOperation(
        JsonOps.HAS_KEY, mixin, ConstantImpl.create(key), JsonPathLiterals.key(key));
  }

  public BooleanExpression hasPath(String path) {
    return Expressions.booleanOperation(JsonOps.HAS_PATH, mixin, JsonPathLiterals.path(path));
  }

  private JsonExpression json(JsonOps operator, Expression<?>... args) {
    var operands = new Expression<?>[args.length + 1];
    operands[0] = mixin;
    System.arraycopy(args, 0, operands, 1, args.length);
    return JsonExpressions.json(ExpressionUtils.operation(JsonNode.class, operator, operands));
  }
}
