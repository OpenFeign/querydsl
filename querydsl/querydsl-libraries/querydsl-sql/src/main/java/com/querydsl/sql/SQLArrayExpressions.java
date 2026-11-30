package com.querydsl.sql;

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.SimpleExpression;
import java.lang.reflect.Array;
import java.util.Arrays;

@Deprecated
public final class SQLArrayExpressions {

  private SQLArrayExpressions() {}

  public static <E> SQLArrayOperation<E[], E> arrayAgg(Expression<E> expr) {
    return new SQLArrayOperation<>(arrayType(expr), elementType(expr), SQLArrayOps.ARRAY_AGG, expr);
  }

  public static <E> SQLArrayOperation<E[], E> arrayAgg(
      Expression<E> expr, OrderSpecifier<?>... order) {
    return new SQLArrayOperation<>(
        arrayType(expr),
        elementType(expr),
        SQLArrayOps.ARRAY_AGG_ORDERED,
        expr,
        ExpressionUtils.orderBy(Arrays.asList(order)));
  }

  public static <E> SimpleExpression<E> any(E[] values) {
    return Expressions.simpleOperation(
        componentType(values), SQLArrayOps.ARRAY_ANY, ConstantImpl.create(values));
  }

  public static <E> SimpleExpression<E> all(E[] values) {
    return Expressions.simpleOperation(
        componentType(values), SQLArrayOps.ARRAY_ALL, ConstantImpl.create(values));
  }

  /** {@code unnest(array) as alias(alias)}: a table source whose one column is the alias. */
  public static <E> SimpleExpression<E> unnest(Expression<?> array, Path<E> alias) {
    return Expressions.simpleOperation(alias.getType(), SQLArrayOps.UNNEST, array, alias);
  }

  public static <E> SimpleExpression<E> unnest(E[] values, Path<E> alias) {
    return unnest(ConstantImpl.create(values), alias);
  }

  @SuppressWarnings("unchecked")
  private static <E> Class<E[]> arrayType(Expression<E> expr) {
    return (Class<E[]>) Array.newInstance(expr.getType(), 0).getClass();
  }

  @SuppressWarnings("unchecked")
  private static <E> Class<E> elementType(Expression<E> expr) {
    return (Class<E>) expr.getType();
  }

  @SuppressWarnings("unchecked")
  private static <E> Class<E> componentType(E[] values) {
    return (Class<E>) values.getClass().getComponentType();
  }
}
