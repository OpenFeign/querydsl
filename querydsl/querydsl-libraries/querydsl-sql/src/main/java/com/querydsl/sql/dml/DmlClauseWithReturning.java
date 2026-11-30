package com.querydsl.sql.dml;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Projections;

/** DML clause that can return the affected rows, where the dialect supports RETURNING */
@Deprecated
public interface DmlClauseWithReturning {

  <T> SQLReturning<T> returning(Expression<T> expr);

  default SQLReturning<Tuple> returning(Expression<?>... exprs) {
    return returning(Projections.tuple(exprs));
  }
}
