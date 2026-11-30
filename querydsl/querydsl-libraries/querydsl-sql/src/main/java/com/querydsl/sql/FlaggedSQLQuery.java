package com.querydsl.sql;

import com.querydsl.core.JoinFlag;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.support.QueryMixin;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import org.jetbrains.annotations.ApiStatus;

/**
 * Core of the SQL query mix-ins, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface FlaggedSQLQuery<Q extends FlaggedSQLQuery<Q>> {

  @ApiStatus.Internal
  QueryMixin<Q> getQueryMixin();

  /**
   * Add the given query flag
   *
   * @param flag query flag
   * @return the current object
   */
  default Q addFlag(QueryFlag flag) {
    return getQueryMixin().addFlag(flag);
  }

  /**
   * Add the given String literal as query flag
   *
   * @param position position
   * @param flag query flag
   * @return the current object
   */
  default Q addFlag(Position position, String flag) {
    return addFlag(new QueryFlag(position, flag));
  }

  /**
   * Add the given Expression as a query flag
   *
   * @param position position
   * @param flag query flag
   * @return the current object
   */
  default Q addFlag(Position position, Expression<?> flag) {
    return addFlag(new QueryFlag(position, flag));
  }

  /**
   * Add the given prefix and expression as a general query flag
   *
   * @param position position of the flag
   * @param prefix prefix for the flag
   * @param expr expression of the flag
   * @return the current object
   */
  default Q addFlag(Position position, String prefix, Expression<?> expr) {
    return addFlag(position, Expressions.template(expr.getType(), prefix + "{0}", expr));
  }

  /**
   * Add the given String literal as a join flag to the last added join with the position
   * BEFORE_TARGET
   *
   * @param flag join flag
   * @return the current object
   */
  default Q addJoinFlag(String flag) {
    return addJoinFlag(flag, JoinFlag.Position.BEFORE_TARGET);
  }

  /**
   * Add the given String literal as a join flag to the last added join
   *
   * @param flag join flag
   * @param position position
   * @return the current object
   */
  default Q addJoinFlag(String flag, JoinFlag.Position position) {
    return getQueryMixin().addJoinFlag(new JoinFlag(flag, position));
  }
}
