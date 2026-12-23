package com.querydsl.sql.mysql;

import com.querydsl.core.JoinFlag;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.sql.FlaggedSQLQuery;
import com.querydsl.sql.MySQLTemplates;
import java.io.File;

/**
 * MySQL extensions, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface MySQLCommonQuery<Q extends MySQLCommonQuery<Q>> extends FlaggedSQLQuery<Q> {

  /**
   * For SQL_BIG_RESULT, MySQL directly uses disk-based temporary tables if needed, and prefers
   * sorting to using a temporary table with a key on the GROUP BY elements.
   *
   * @return the current object
   */
  default Q bigResult() {
    return addFlag(Position.AFTER_SELECT, "sql_big_result ");
  }

  /**
   * SQL_BUFFER_RESULT forces the result to be put into a temporary table. This helps MySQL free the
   * table locks early and helps in cases where it takes a long time to send the result set to the
   * client. This option can be used only for top-level SELECT statements, not for subqueries or
   * following UNION.
   *
   * @return the current object
   */
  default Q bufferResult() {
    return addFlag(Position.AFTER_SELECT, "sql_buffer_result ");
  }

  /**
   * SQL_CACHE tells MySQL to store the result in the query cache if it is cacheable and the value
   * of the query_cache_type system variable is 2 or DEMAND.
   *
   * @return the current object
   */
  default Q cache() {
    return addFlag(Position.AFTER_SELECT, "sql_cache ");
  }

  /**
   * SQL_CALC_FOUND_ROWS tells MySQL to calculate how many rows there would be in the result set,
   * disregarding any LIMIT clause. The number of rows can then be retrieved with SELECT
   * FOUND_ROWS().
   *
   * @return the current object
   */
  default Q calcFoundRows() {
    return addFlag(Position.AFTER_SELECT, "sql_calc_found_rows ");
  }

  /**
   * HIGH_PRIORITY gives the SELECT higher priority than a statement that updates a table. You
   * should use this only for queries that are very fast and must be done at once.
   *
   * @return the current object
   */
  default Q highPriority() {
    return addFlag(Position.AFTER_SELECT, "high_priority ");
  }

  /**
   * SELECT ... INTO var_list selects column values and stores them into variables.
   *
   * @param var variable name
   * @return the current object
   */
  default Q into(String var) {
    return addFlag(Position.END, "\ninto " + var);
  }

  /**
   * SELECT ... INTO DUMPFILE writes a single row to a file without any formatting.
   *
   * @param file file to write to
   * @return the current object
   */
  default Q intoDumpfile(File file) {
    return addFlag(Position.END, "\ninto dumpfile '" + escapedPath(file) + "'");
  }

  /**
   * SELECT ... INTO OUTFILE writes the selected rows to a file. Column and line terminators c an be
   * specified to produce a specific output format.
   *
   * @param file file to write to
   * @return the current object
   */
  default Q intoOutfile(File file) {
    return addFlag(Position.END, "\ninto outfile '" + escapedPath(file) + "'");
  }

  private static String escapedPath(File file) {
    return MySQLTemplates.DEFAULT.escapeLiteral(file.getPath());
  }

  /**
   * Using LOCK IN SHARE MODE sets a shared lock that permits other transactions to read the
   * examined rows but not to update or delete them.
   *
   * @return the current object
   */
  default Q lockInShareMode() {
    return addFlag(Position.END, "\nlock in share mode ");
  }

  /**
   * With SQL_NO_CACHE, the server does not use the query cache. It neither checks the query cache
   * to see whether the result is already cached, nor does it cache the query result.
   *
   * @return the current object
   */
  default Q noCache() {
    return addFlag(Position.AFTER_SELECT, "sql_no_cache ");
  }

  /**
   * For SQL_SMALL_RESULT, MySQL uses fast temporary tables to store the resulting table instead of
   * using sorting. This should not normally be needed.
   *
   * @return the current object
   */
  default Q smallResult() {
    return addFlag(Position.AFTER_SELECT, "sql_small_result ");
  }

  /**
   * STRAIGHT_JOIN forces the optimizer to join the tables in the order in which they are listed in
   * the FROM clause. You can use this to speed up a query if the optimizer joins the tables in
   * nonoptimal order. STRAIGHT_JOIN also can be used in the table_references list.
   *
   * @return the current object
   */
  default Q straightJoin() {
    return addFlag(Position.AFTER_SELECT, "straight_join ");
  }

  /**
   * You can use FORCE INDEX, which acts like USE INDEX (index_list) but with the addition that a
   * table scan is assumed to be very expensive. In other words, a table scan is used only if there
   * is no way to use one of the given indexes to find rows in the table.
   *
   * @param indexes index names
   * @return the current object
   */
  default Q forceIndex(String... indexes) {
    return addJoinFlag(" force index (" + String.join(", ", indexes) + ")", JoinFlag.Position.END);
  }

  /**
   * The alternative syntax IGNORE INDEX (index_list) can be used to tell MySQL to not use some
   * particular index or indexes.
   *
   * @param indexes index names
   * @return the current object
   */
  default Q ignoreIndex(String... indexes) {
    return addJoinFlag(" ignore index (" + String.join(", ", indexes) + ")", JoinFlag.Position.END);
  }

  /**
   * By specifying USE INDEX (index_list), you can tell MySQL to use only one of the named indexes
   * to find rows in the table.
   *
   * @param indexes index names
   * @return the current object
   */
  default Q useIndex(String... indexes) {
    return addJoinFlag(" use index (" + String.join(", ", indexes) + ")", JoinFlag.Position.END);
  }

  /**
   * The GROUP BY clause permits a WITH ROLLUP modifier that causes extra rows to be added to the
   * summary output. These rows represent higher-level (or super-aggregate) summary operations.
   * ROLLUP thus enables you to answer questions at multiple levels of analysis with a single query.
   * It can be used, for example, to provide support for OLAP (Online Analytical Processing)
   * operations.
   *
   * @return the current object
   */
  default Q withRollup() {
    return addFlag(Position.AFTER_GROUP_BY, "\nwith rollup ");
  }
}
