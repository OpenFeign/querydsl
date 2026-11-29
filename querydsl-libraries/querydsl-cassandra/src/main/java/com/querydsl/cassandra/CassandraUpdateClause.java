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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * A CQL {@code UPDATE}. Primary key columns cannot be set, and every partition key column must be
 * restricted.
 *
 * @param <T> entity type
 */
public class CassandraUpdateClause<T> extends AbstractConditionalClause<CassandraUpdateClause<T>> {

  private final Map<Path<?>, Object> assignments = new LinkedHashMap<>();

  @Nullable private Integer ttl;

  public CassandraUpdateClause(@Nullable CqlSession session, CqlEntityPathBase<T> entity) {
    this(session, CqlTemplates.DEFAULT, entity);
  }

  public CassandraUpdateClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<T> entity) {
    super(session, templates, entity);
  }

  public <V> CassandraUpdateClause<T> set(Path<V> path, @Nullable V value) {
    entity.requireNonKeyColumns(List.of(path), "set");
    assignments.put(path, value);
    return this;
  }

  /** Sets the time to live of the written values, in seconds. */
  public CassandraUpdateClause<T> usingTtl(int seconds) {
    this.ttl = seconds;
    return this;
  }

  @Override
  void serialize(CqlSerializer serializer) {
    if (assignments.isEmpty()) {
      throw new IllegalStateException("An update needs at least one set()");
    }
    var wherePredicate = requireWherePredicate("UPDATE");
    serializer.append("update ");
    serializer.appendTableName();
    serializer.appendUsingClause(ttl, timestamp);
    var first = true;
    for (Map.Entry<Path<?>, Object> assignment : assignments.entrySet()) {
      serializer.append(first ? " set " : ", ").handle(assignment.getKey()).append(" = ");
      serializer.visitConstant(assignment.getValue());
      first = false;
    }
    serializer.appendWhereClause(wherePredicate);
    serializer.appendIfClause(ifClause);
  }
}
