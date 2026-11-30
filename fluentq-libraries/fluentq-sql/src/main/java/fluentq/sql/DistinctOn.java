package fluentq.sql;

import fluentq.core.QueryFlag.Position;
import fluentq.core.types.Expression;
import fluentq.core.types.ExpressionUtils;
import fluentq.core.types.dsl.Expressions;

/**
 * {@code DISTINCT ON} support, shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
public interface DistinctOn<Q extends DistinctOn<Q>> extends SQLQueryFeatures<Q> {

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
