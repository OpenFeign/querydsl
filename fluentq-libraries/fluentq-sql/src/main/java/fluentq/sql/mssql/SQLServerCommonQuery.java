package fluentq.sql.mssql;

import fluentq.core.JoinFlag;
import fluentq.sql.FlaggedSQLQuery;

/**
 * SQL Server extensions
 *
 * @param <Q> concrete query type
 */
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
