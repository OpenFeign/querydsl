package com.querydsl.sql;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.dsl.Expressions;

/**
 * {@code DISTINCT ON} support, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface DistinctOn<Q extends DistinctOn<Q>> extends SQLQueryFeatures<Q> {

  /**
   * adds a DISTINCT ON clause
   *
   * @param exprs
   * @return
   */
  default Q distinctOn(Expression<?>... exprs) {
    return addFlag(
        Position.AFTER_SELECT,
        Expressions.template(
            Object.class, "distinct on({0}) ", ExpressionUtils.list(Object.class, exprs)));
  }
}
