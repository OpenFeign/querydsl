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
import com.querydsl.core.types.Visitor;

@Deprecated
final class JsonOperation extends JsonExpression {

  private static final long serialVersionUID = -1904315861372712170L;

  JsonOperation(Expression<JsonNode> mixin) {
    super(mixin);
  }

  @Override
  public <R, C> R accept(Visitor<R, C> v, C context) {
    return mixin.accept(v, context);
  }
}
