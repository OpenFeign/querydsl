package com.querydsl.sql;

import com.querydsl.core.QueryException;
import org.jetbrains.annotations.ApiStatus;

/**
 * Row locking clauses, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface RowLockingQuery<Q extends RowLockingQuery<Q>> extends FlaggedSQLQuery<Q> {

  @ApiStatus.Internal
  RowLockingSyntax getRowLockingSyntax();

  /**
   * If you use forUpdate() with a backend that uses page or row locks, rows examined by the query
   * are write-locked until the end of the current transaction.
   *
   * <p>Not supported for SQLite, CUBRID and DuckDB
   *
   * @return the current object
   */
  default Q forUpdate() {
    return addFlag(getRowLockingSyntax().forUpdateFlag());
  }

  /**
   * FOR SHARE causes the rows retrieved by the SELECT statement to be locked as though for update.
   *
   * <p>Supported by MySQL, PostgreSQL, SQLServer.
   *
   * @return the current object
   * @throws QueryException if the FOR SHARE is not supported.
   */
  default Q forShare() {
    return forShare(false);
  }

  /**
   * FOR SHARE causes the rows retrieved by the SELECT statement to be locked as though for update.
   *
   * <p>Supported by MySQL, PostgreSQL, SQLServer.
   *
   * @param fallbackToForUpdate if the FOR SHARE is not supported and this parameter is <code>true
   *     </code>, the {@link #forUpdate()} functionality will be used.
   * @return the current object
   * @throws QueryException if the FOR SHARE is not supported and <i>fallbackToForUpdate</i> is set
   *     to <code>false</code>.
   */
  default Q forShare(boolean fallbackToForUpdate) {
    var syntax = getRowLockingSyntax();
    if (syntax.forShareSupported()) {
      return addFlag(syntax.forShareFlag());
    }
    if (fallbackToForUpdate) {
      return forUpdate();
    }
    throw new QueryException("Using forShare() is not supported");
  }
}
