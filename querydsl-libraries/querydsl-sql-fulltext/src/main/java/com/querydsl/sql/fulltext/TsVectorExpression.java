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

/**
 * {@code TsVectorExpression} is a PostgreSQL {@code tsvector} column or value. The {@code config}
 * argument is a text search configuration name such as {@code english}. Search text is always bound
 * as a statement parameter.
 */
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

  /**
   * Matches {@code to_tsquery}, which understands {@code &}, {@code |}, {@code !} and {@code <->}
   */
  public BooleanExpression query(String text) {
    return matches(toTsQuery(text));
  }

  public BooleanExpression query(String config, String text) {
    return matches(toTsQuery(config, text));
  }

  public BooleanExpression plain(String text) {
    return matches(plainToTsQuery(text));
  }

  public BooleanExpression plain(String config, String text) {
    return matches(plainToTsQuery(config, text));
  }

  public BooleanExpression phrase(String text) {
    return matches(phraseToTsQuery(text));
  }

  public BooleanExpression phrase(String config, String text) {
    return matches(phraseToTsQuery(config, text));
  }

  /**
   * Matches {@code websearch_to_tsquery}, which understands quotes, {@code or} and {@code -}, and
   * never raises a syntax error
   */
  public BooleanExpression websearch(String text) {
    return matches(websearchToTsQuery(text));
  }

  public BooleanExpression websearch(String config, String text) {
    return matches(websearchToTsQuery(config, text));
  }

  public TsQueryExpression toTsQuery(String text) {
    return tsQuery(FullTextOps.TO_TSQUERY, new BoundText(text));
  }

  public TsQueryExpression toTsQuery(String config, String text) {
    return tsQuery(
        FullTextOps.TO_TSQUERY_WITH_CONFIG, RegConfig.literal(config), new BoundText(text));
  }

  public TsQueryExpression plainToTsQuery(String text) {
    return tsQuery(FullTextOps.PLAINTO_TSQUERY, new BoundText(text));
  }

  public TsQueryExpression plainToTsQuery(String config, String text) {
    return tsQuery(
        FullTextOps.PLAINTO_TSQUERY_WITH_CONFIG, RegConfig.literal(config), new BoundText(text));
  }

  public TsQueryExpression phraseToTsQuery(String text) {
    return tsQuery(FullTextOps.PHRASETO_TSQUERY, new BoundText(text));
  }

  public TsQueryExpression phraseToTsQuery(String config, String text) {
    return tsQuery(
        FullTextOps.PHRASETO_TSQUERY_WITH_CONFIG, RegConfig.literal(config), new BoundText(text));
  }

  public TsQueryExpression websearchToTsQuery(String text) {
    return tsQuery(FullTextOps.WEBSEARCH_TO_TSQUERY, new BoundText(text));
  }

  public TsQueryExpression websearchToTsQuery(String config, String text) {
    return tsQuery(
        FullTextOps.WEBSEARCH_TO_TSQUERY_WITH_CONFIG,
        RegConfig.literal(config),
        new BoundText(text));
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

  private static TsQueryExpression tsQuery(FullTextOps op, Expression<?>... args) {
    return new TsQueryExpression(Expressions.stringOperation(op, args));
  }
}
