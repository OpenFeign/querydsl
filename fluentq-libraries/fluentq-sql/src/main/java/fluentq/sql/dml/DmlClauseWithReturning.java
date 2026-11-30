package fluentq.sql.dml;

import fluentq.core.Tuple;
import fluentq.core.types.Expression;
import fluentq.core.types.Projections;

/** DML clause that can return the affected rows, where the dialect supports RETURNING */
public interface DmlClauseWithReturning {

  <T> SQLReturning<T> returning(Expression<T> expr);

  default SQLReturning<Tuple> returning(Expression<?>... exprs) {
    return returning(Projections.tuple(exprs));
  }
}
