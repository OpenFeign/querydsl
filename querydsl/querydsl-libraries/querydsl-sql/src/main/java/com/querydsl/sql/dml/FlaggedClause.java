package com.querydsl.sql.dml;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;

/**
 * DML clause that accepts query flags, implemented by the JDBC and the R2DBC clauses
 *
 * @param <C> concrete clause type
 */
@Deprecated
public interface FlaggedClause<C extends FlaggedClause<C>> {

  C addFlag(Position position, String flag);

  C addFlag(Position position, Expression<?> flag);
}
