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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Visitor;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.SimpleExpression;
import java.io.Serial;

/** {@code TsVectorExpression} is a PostgreSQL {@code tsvector} column or value */
public class TsVectorExpression extends SimpleExpression<TsVector> {

  @Serial private static final long serialVersionUID = -6503010713962284318L;

  public TsVectorExpression(Expression<TsVector> mixin) {
    super(mixin);
  }

  @Override
  public <R, C> R accept(Visitor<R, C> v, C context) {
    return mixin.accept(v, context);
  }

  /** {@code tsvector @@ tsquery} */
  public BooleanExpression matches(TsQueryExpression query) {
    return Expressions.booleanOperation(FullTextOps.TS_MATCH, this, query);
  }

  public NumberExpression<Float> rank(TsQueryExpression query) {
    return Expressions.numberOperation(Float.class, FullTextOps.TS_RANK, this, query);
  }

  /**
   * @param normalization the {@code ts_rank} normalization bit mask, for example {@code 32} to
   *     scale the rank into the range zero to one
   */
  public NumberExpression<Float> rank(TsQueryExpression query, int normalization) {
    return Expressions.numberOperation(
        Float.class,
        FullTextOps.TS_RANK_NORMALIZED,
        this,
        query,
        ConstantImpl.create(normalization));
  }

  /** Cover density ranking, which also weighs how close the matching lexemes are */
  public NumberExpression<Float> rankCd(TsQueryExpression query) {
    return Expressions.numberOperation(Float.class, FullTextOps.TS_RANK_CD, this, query);
  }

  public NumberExpression<Float> rankCd(TsQueryExpression query, int normalization) {
    return Expressions.numberOperation(
        Float.class,
        FullTextOps.TS_RANK_CD_NORMALIZED,
        this,
        query,
        ConstantImpl.create(normalization));
  }
}
