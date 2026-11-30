package com.querydsl.sql;

import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.PathMetadataFactory;
import com.querydsl.core.types.dsl.SimplePath;
import com.querydsl.core.util.PrimitiveUtils;
import java.io.Serial;

@Deprecated
public class SQLArrayPath<A, E> extends SimplePath<A> implements SQLArrayExpression<A, E> {

  @Serial private static final long serialVersionUID = -3470542217409425093L;

  private final Class<E> elementType;

  public SQLArrayPath(Class<? extends A> type, String variable) {
    this(type, PathMetadataFactory.forVariable(variable));
  }

  public SQLArrayPath(Class<? extends A> type, Path<?> parent, String property) {
    this(type, PathMetadataFactory.forProperty(parent, property));
  }

  @SuppressWarnings("unchecked")
  public SQLArrayPath(Class<? extends A> type, PathMetadata metadata) {
    super(type, metadata);
    this.elementType = (Class<E>) PrimitiveUtils.wrap(type.getComponentType());
  }

  @Override
  public Class<E> getElementType() {
    return elementType;
  }
}
