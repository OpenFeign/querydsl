package fluentq.sql;

import fluentq.core.types.ConstantImpl;
import fluentq.core.types.Expression;
import fluentq.core.types.ExpressionUtils;
import fluentq.core.types.Ops;
import fluentq.core.types.dsl.BooleanExpression;
import fluentq.core.types.dsl.Expressions;
import fluentq.core.types.dsl.NumberExpression;
import fluentq.core.types.dsl.SimpleExpression;

/**
 * SQL array operations. PostgreSQL supports all of them; H2 and HSQLDB lack {@code length}, {@code
 * contains}, {@code containedBy} and {@code overlaps}, and HSQLDB also lacks {@code append}.
 *
 * @param <A> array type
 * @param <E> element type
 */
public interface SQLArrayExpression<A, E> extends Expression<A> {

  Class<E> getElementType();

  /** One-based, as SQL arrays are. */
  default SimpleExpression<E> element(int index) {
    return element(ExpressionUtils.template(Integer.class, String.valueOf(index)));
  }

  default SimpleExpression<E> element(Expression<Integer> index) {
    return Expressions.simpleOperation(getElementType(), SQLArrayOps.ARRAY_ELEMENT, this, index);
  }

  default NumberExpression<Integer> cardinality() {
    return Expressions.numberOperation(Integer.class, Ops.ARRAY_SIZE, this);
  }

  default NumberExpression<Integer> length(int dimension) {
    return Expressions.numberOperation(
        Integer.class,
        SQLArrayOps.ARRAY_LENGTH,
        this,
        ExpressionUtils.template(Integer.class, String.valueOf(dimension)));
  }

  default SimpleExpression<E> any() {
    return Expressions.simpleOperation(getElementType(), SQLArrayOps.ARRAY_ANY, this);
  }

  default SimpleExpression<E> all() {
    return Expressions.simpleOperation(getElementType(), SQLArrayOps.ARRAY_ALL, this);
  }

  default BooleanExpression contains(A values) {
    return contains(ConstantImpl.create(values));
  }

  default BooleanExpression contains(Expression<A> values) {
    return Expressions.booleanOperation(SQLArrayOps.ARRAY_CONTAINS, this, values);
  }

  default BooleanExpression containedBy(A values) {
    return containedBy(ConstantImpl.create(values));
  }

  default BooleanExpression containedBy(Expression<A> values) {
    return Expressions.booleanOperation(SQLArrayOps.ARRAY_CONTAINED_BY, this, values);
  }

  default BooleanExpression overlaps(A values) {
    return overlaps(ConstantImpl.create(values));
  }

  default BooleanExpression overlaps(Expression<A> values) {
    return Expressions.booleanOperation(SQLArrayOps.ARRAY_OVERLAPS, this, values);
  }

  default SQLArrayOperation<A, E> append(E element) {
    return append(ConstantImpl.create(element));
  }

  default SQLArrayOperation<A, E> append(Expression<E> element) {
    return new SQLArrayOperation<>(
        getType(), getElementType(), SQLArrayOps.ARRAY_APPEND, this, element);
  }

  default SQLArrayOperation<A, E> concat(A values) {
    return concat(ConstantImpl.create(values));
  }

  default SQLArrayOperation<A, E> concat(Expression<A> values) {
    return new SQLArrayOperation<>(
        getType(), getElementType(), SQLArrayOps.ARRAY_CONCAT, this, values);
  }
}
