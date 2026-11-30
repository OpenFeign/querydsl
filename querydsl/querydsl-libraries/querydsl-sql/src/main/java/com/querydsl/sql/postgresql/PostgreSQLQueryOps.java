package com.querydsl.sql.postgresql;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.sql.DistinctOn;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.RowLocking;

/**
 * PostgreSQL extensions, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface PostgreSQLQueryOps<Q extends PostgreSQLQueryOps<Q>>
    extends RowLocking<Q>, DistinctOn<Q> {

  /**
   * With NOWAIT, the statement reports an error, rather than waiting, if a selected row cannot be
   * locked immediately.
   *
   * @return the current object
   */
  default Q noWait() {
    return addFlag(rowLockingFlags().noWait());
  }

  /**
   * FOR UPDATE / FOR SHARE OF tables
   *
   * @param paths tables
   * @return the current object
   */
  default Q of(RelationalPath<?>... paths) {
    var quoter = rowLockingFlags().identifierQuoter();
    var builder = new StringBuilder(" of ");
    for (RelationalPath<?> path : paths) {
      if (builder.length() > 4) {
        builder.append(", ");
      }
      builder.append(quoter.apply(path.getTableName()));
    }
    return addFlag(Position.END, builder.toString());
  }
}
