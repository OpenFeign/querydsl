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
package com.querydsl.sql.schema;

import com.querydsl.core.types.Expression;
import java.io.Serial;
import java.io.Serializable;

/** A column default: a literal value, a Querydsl expression or raw SQL. */
public final class DefaultValue implements Serializable {

  @Serial private static final long serialVersionUID = 2939236095457946452L;

  public enum Kind {
    LITERAL,
    EXPRESSION,
    SQL
  }

  private final Kind kind;

  private final Serializable value;

  private DefaultValue(Kind kind, Serializable value) {
    this.kind = kind;
    this.value = value;
  }

  static DefaultValue literal(Serializable value) {
    return new DefaultValue(Kind.LITERAL, value);
  }

  static DefaultValue expression(Expression<?> expression) {
    return new DefaultValue(Kind.EXPRESSION, expression);
  }

  static DefaultValue sql(String sql) {
    return new DefaultValue(Kind.SQL, sql);
  }

  public Kind getKind() {
    return kind;
  }

  public Object getValue() {
    return value;
  }
}
