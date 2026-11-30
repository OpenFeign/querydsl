package com.querydsl.sql.postgresql;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.RowLockingQuery;

/**
 * PostgreSQL extensions, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface PostgreSQLCommonQuery<Q extends PostgreSQLCommonQuery<Q>>
    extends RowLockingQuery<Q> {

  /**
   * With NOWAIT, the statement reports an error, rather than waiting, if a selected row cannot be
   * locked immediately.
   *
   * @return the current object
   */
  default Q noWait() {
    return addFlag(getRowLockingSyntax().noWaitFlag());
  }

  /**
   * FOR UPDATE / FOR SHARE OF tables
   *
   * @param paths tables
   * @return the current object
   */
  default Q of(RelationalPath<?>... paths) {
    var quoter = getRowLockingSyntax().identifierQuoter();
    var builder = new StringBuilder(" of ");
    for (RelationalPath<?> path : paths) {
      if (builder.length() > 4) {
        builder.append(", ");
      }
      builder.append(quoter.apply(path.getTableName()));
    }
    return addFlag(Position.END, builder.toString());
  }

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
