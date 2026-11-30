package fluentq.sql;

import fluentq.core.types.Path;
import fluentq.core.types.PathMetadata;
import fluentq.core.types.PathMetadataFactory;
import fluentq.core.types.dsl.SimplePath;
import fluentq.core.util.PrimitiveUtils;
import java.io.Serial;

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
