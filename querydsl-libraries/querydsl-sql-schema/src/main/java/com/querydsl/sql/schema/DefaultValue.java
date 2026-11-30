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
import com.querydsl.sql.Configuration;
import java.io.Serializable;

/** A column default: a literal value, a Querydsl expression or raw SQL. */
public sealed interface DefaultValue extends Serializable {

  String render(DdlDialect dialect, Configuration configuration);

  record Literal(Serializable value) implements DefaultValue {

    @Override
    public String render(DdlDialect dialect, Configuration configuration) {
      return configuration.asLiteral(value);
    }
  }

  record Expr(Expression<?> expression) implements DefaultValue {

    @Override
    public String render(DdlDialect dialect, Configuration configuration) {
      return dialect.renderDefaultExpression(
          DdlExpressionSerializer.render(configuration, expression));
    }
  }

  record Sql(String sql) implements DefaultValue {

    @Override
    public String render(DdlDialect dialect, Configuration configuration) {
      return sql;
    }
  }
}
