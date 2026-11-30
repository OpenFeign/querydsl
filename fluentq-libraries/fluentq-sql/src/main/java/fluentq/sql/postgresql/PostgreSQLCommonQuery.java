package fluentq.sql.postgresql;

import fluentq.core.QueryFlag.Position;
import fluentq.core.types.Expression;
import fluentq.core.types.ExpressionUtils;
import fluentq.core.types.dsl.Expressions;
import fluentq.sql.RelationalPath;
import fluentq.sql.RowLockingQuery;

/**
 * PostgreSQL extensions, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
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
