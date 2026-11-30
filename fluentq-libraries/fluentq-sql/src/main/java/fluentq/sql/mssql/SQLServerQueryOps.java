package fluentq.sql.mssql;

import fluentq.core.JoinFlag;
import fluentq.sql.SQLQueryFeatures;

/**
 * SQL Server extensions
 *
 * @param <Q> concrete query type
 */
public interface SQLServerQueryOps<Q extends SQLServerQueryOps<Q>> extends SQLQueryFeatures<Q> {

  /**
   * Set the table hints
   *
   * @param tableHints table hints
   * @return the current object
   */
  default Q tableHints(SQLServerTableHints... tableHints) {
    if (tableHints.length == 0) {
      return queryMixin().getSelf();
    }
    return addJoinFlag(SQLServerGrammar.tableHints(tableHints), JoinFlag.Position.BEFORE_CONDITION);
  }
}
