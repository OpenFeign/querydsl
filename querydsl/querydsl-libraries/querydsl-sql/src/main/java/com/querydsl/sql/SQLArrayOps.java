package com.querydsl.sql;

import com.querydsl.core.types.Operator;

@Deprecated
public enum SQLArrayOps implements Operator {
  ARRAY_ELEMENT(Object.class),
  ARRAY_LENGTH(Integer.class),
  ARRAY_ANY(Object.class),
  ARRAY_ALL(Object.class),
  ARRAY_CONTAINS(Boolean.class),
  ARRAY_CONTAINED_BY(Boolean.class),
  ARRAY_OVERLAPS(Boolean.class),
  ARRAY_APPEND(Object.class),
  ARRAY_CONCAT(Object.class),
  ARRAY_AGG(Object.class),
  ARRAY_AGG_ORDERED(Object.class),
  UNNEST(Object.class);

  private final Class<?> type;

  SQLArrayOps(Class<?> type) {
    this.type = type;
  }

  @Override
  public Class<?> getType() {
    return type;
  }
}
