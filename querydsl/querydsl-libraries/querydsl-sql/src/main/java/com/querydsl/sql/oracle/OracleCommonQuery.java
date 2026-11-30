package com.querydsl.sql.oracle;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Predicate;
import com.querydsl.sql.FlaggedSQLQuery;

/**
 * Oracle hierarchical query extensions
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface OracleCommonQuery<Q extends OracleCommonQuery<Q>> extends FlaggedSQLQuery<Q> {

  /**
   * CONNECT BY specifies the relationship between parent rows and child rows of the hierarchy.
   *
   * @param cond condition
   * @return the current object
   */
  default Q connectByPrior(Predicate cond) {
    return addFlag(Position.BEFORE_ORDER, "\nconnect by prior ", cond);
  }

  /**
   * CONNECT BY specifies the relationship between parent rows and child rows of the hierarchy.
   *
   * @param cond condition
   * @return the current object
   */
  default Q connectBy(Predicate cond) {
    return addFlag(Position.BEFORE_ORDER, "\nconnect by ", cond);
  }

  /**
   * CONNECT BY specifies the relationship between parent rows and child rows of the hierarchy.
   *
   * @param cond condition
   * @return the current object
   */
  default Q connectByNocyclePrior(Predicate cond) {
    return addFlag(Position.BEFORE_ORDER, "\nconnect by nocycle prior ", cond);
  }

  /**
   * START WITH specifies the root row(s) of the hierarchy.
   *
   * @param cond condition
   * @return the current object
   */
  default Q startWith(Predicate cond) {
    return addFlag(Position.BEFORE_ORDER, "\nstart with ", cond);
  }

  /**
   * ORDER SIBLINGS BY preserves any ordering specified in the hierarchical query clause and then
   * applies the order_by_clause to the siblings of the hierarchy.
   *
   * @param path path
   * @return the current object
   */
  default Q orderSiblingsBy(Expression<?> path) {
    return addFlag(Position.BEFORE_ORDER, "\norder siblings by ", path);
  }
}
