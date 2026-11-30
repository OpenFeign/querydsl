package com.querydsl.sql;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Operator;
import com.querydsl.core.types.dsl.SimpleOperation;
import java.io.Serial;

@Deprecated
public class SQLArrayOperation<A, E> extends SimpleOperation<A>
    implements SQLArrayExpression<A, E> {

  @Serial private static final long serialVersionUID = 5815362749914470625L;

  private final Class<E> elementType;

  protected SQLArrayOperation(
      Class<? extends A> type, Class<E> elementType, Operator op, Expression<?>... args) {
    super(type, op, args);
    this.elementType = elementType;
  }

  @Override
  public Class<E> getElementType() {
    return elementType;
  }
}
