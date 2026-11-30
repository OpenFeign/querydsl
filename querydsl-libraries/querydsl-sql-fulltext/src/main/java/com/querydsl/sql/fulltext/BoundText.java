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
package com.querydsl.sql.fulltext;

import com.querydsl.core.types.Constant;
import com.querydsl.core.types.ExpressionBase;
import com.querydsl.core.types.Visitor;
import com.querydsl.sql.SQLSerializer;
import java.io.Serial;
import java.util.Objects;

/** A text constant that is bound as a statement parameter even when literals are enabled */
final class BoundText extends ExpressionBase<String> implements Constant<String> {

  @Serial private static final long serialVersionUID = 6071925526870184211L;

  private final String text;

  BoundText(String text) {
    super(String.class);
    this.text = Objects.requireNonNull(text, "full-text search text must not be null");
  }

  @Override
  public <R, C> R accept(Visitor<R, C> v, C context) {
    if (v instanceof SQLSerializer serializer && serializer.isUseLiterals()) {
      serializer.setUseLiterals(false);
      try {
        serializer.visitConstant(text);
      } finally {
        serializer.setUseLiterals(true);
      }
      return null;
    }
    return v.visit(this, context);
  }

  @Override
  public String getConstant() {
    return text;
  }

  @Override
  public boolean equals(Object o) {
    return o == this || (o instanceof Constant<?> constant && text.equals(constant.getConstant()));
  }
}
