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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Visitor;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.SimpleExpression;
import com.querydsl.core.types.dsl.StringExpression;
import java.io.Serial;

/** {@code TsQueryExpression} is a PostgreSQL {@code tsquery}, selected in its text form */
public class TsQueryExpression extends SimpleExpression<String> {

  @Serial private static final long serialVersionUID = 2851349020461723907L;

  public TsQueryExpression(Expression<String> mixin) {
    super(mixin);
  }

  @Override
  public <R, C> R accept(Visitor<R, C> v, C context) {
    return mixin.accept(v, context);
  }

  /** {@code ts_headline}, the document with the matches of this query marked */
  public StringExpression headline(Expression<String> document) {
    return Expressions.stringOperation(FullTextOps.TS_HEADLINE, document, this);
  }

  public StringExpression headline(String config, Expression<String> document) {
    return Expressions.stringOperation(
        FullTextOps.TS_HEADLINE_WITH_CONFIG, RegConfig.literal(config), document, this);
  }

  /**
   * @param options {@code ts_headline} options, for example {@code StartSel=<b>, StopSel=</b>}
   */
  public StringExpression headline(String config, Expression<String> document, String options) {
    return Expressions.stringOperation(
        FullTextOps.TS_HEADLINE_WITH_CONFIG_AND_OPTIONS,
        RegConfig.literal(config),
        document,
        this,
        new BoundText(options));
  }
}
