/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.querydsl.core.types.Path;
import java.lang.reflect.InvocationTargetException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A CQL {@code INSERT}. Cassandra inserts are upserts: an existing row with the same primary key is
 * overwritten column by column.
 *
 * @param <T> entity type
 */
public class CassandraInsertClause<T> extends AbstractCassandraClause<CassandraInsertClause<T>> {

  private final Map<Path<?>, Object> valuesByColumn = new LinkedHashMap<>();

  @Nullable private Integer ttl;

  public CassandraInsertClause(@Nullable CqlSession session, CqlEntityPathBase<T> entity) {
    this(session, CqlTemplates.DEFAULT, entity);
  }

  public CassandraInsertClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<T> entity) {
    super(session, templates, entity);
  }

  public <V> CassandraInsertClause<T> set(Path<V> path, @Nullable V value) {
    valuesByColumn.put(path, value);
    return this;
  }

  /**
   * Sets every column from the non-null properties of the entity. Null properties are left out, so
   * an existing row keeps its old values for them.
   */
  public CassandraInsertClause<T> populate(T bean) {
    for (Path<?> column : entity.getColumnPaths()) {
      var propertyValue = readProperty(bean, column.getMetadata().getName());
      if (propertyValue != null) {
        valuesByColumn.put(column, propertyValue);
      }
    }
    return this;
  }

  /** Makes the insert a lightweight transaction that only applies if the row does not exist. */
  public CassandraInsertClause<T> ifNotExists() {
    this.ifClause = CqlIfClause.NOT_EXISTS;
    return this;
  }

  /** Sets the time to live of the inserted values, in seconds. */
  public CassandraInsertClause<T> usingTtl(int seconds) {
    this.ttl = seconds;
    return this;
  }

  @Override
  void serialize(CqlSerializer serializer) {
    serializer.append("insert into ");
    serializer.appendTableName();
    serializer.append(" (").handle(", ", List.copyOf(valuesByColumn.keySet())).append(") values (");
    var first = true;
    for (Object value : valuesByColumn.values()) {
      serializer.append(first ? "" : ", ");
      serializer.visitConstant(value);
      first = false;
    }
    serializer.append(")");
    serializer.appendIfClause(ifClause);
    serializer.appendUsingClause(ttl, timestamp);
  }

  private static Object readProperty(Object bean, String property) {
    var type = bean.getClass();
    try {
      if (type.isRecord()) {
        return type.getMethod(property).invoke(bean);
      }
      for (var current = type; current != null; current = current.getSuperclass()) {
        for (var field : current.getDeclaredFields()) {
          if (field.getName().equals(property)) {
            field.setAccessible(true);
            return field.get(bean);
          }
        }
      }
      throw new IllegalArgumentException("No field %s in %s".formatted(property, type));
    } catch (IllegalAccessException | NoSuchMethodException | InvocationTargetException e) {
      throw new IllegalArgumentException("Cannot read %s of %s".formatted(property, type), e);
    }
  }
}
