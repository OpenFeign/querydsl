package fluentq.sql.dml;

import fluentq.core.QueryFlag.Position;
import fluentq.core.types.Expression;

/**
 * DML clause that accepts query flags, implemented by the JDBC and the R2DBC clauses
 *
 * @param <C> concrete clause type
 */
public interface FlaggedClause<C extends FlaggedClause<C>> {

  C addFlag(Position position, String flag);

  C addFlag(Position position, Expression<?> flag);
}
