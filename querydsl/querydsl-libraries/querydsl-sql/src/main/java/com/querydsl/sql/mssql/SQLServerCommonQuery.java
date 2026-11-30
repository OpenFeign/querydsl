package com.querydsl.sql.mssql;

import com.querydsl.core.JoinFlag;
import com.querydsl.sql.FlaggedSQLQuery;

/**
 * SQL Server extensions
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface SQLServerCommonQuery<Q extends SQLServerCommonQuery<Q>>
    extends FlaggedSQLQuery<Q> {

  /**
   * Set the table hints
   *
   * @param tableHints table hints
   * @return the current object
   */
  default Q tableHints(SQLServerTableHints... tableHints) {
    if (tableHints.length == 0) {
      return getQueryMixin().getSelf();
    }
    return addJoinFlag(SQLServerGrammar.tableHints(tableHints), JoinFlag.Position.BEFORE_CONDITION);
  }
}
