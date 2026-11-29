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
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import java.util.ArrayList;
import java.util.Arrays;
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
public class CassandraUpdateClause<T> extends AbstractCassandraClause<CassandraUpdateClause<T>> {

  private final Map<Path<?>, Object> assignments = new LinkedHashMap<>();

  private final List<Predicate> where = new ArrayList<>();

  private final List<Predicate> conditions = new ArrayList<>();

  private boolean ifExists;

  @Nullable private Integer ttl;

  public CassandraUpdateClause(@Nullable CqlSession session, CqlEntityPathBase<T> entity) {
    this(session, CqlTemplates.DEFAULT, entity);
  }

  public CassandraUpdateClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<T> entity) {
    super(session, templates, entity);
  }

  public <V> CassandraUpdateClause<T> set(Path<V> path, @Nullable V value) {
    CqlStatements.rejectPrimaryKeyColumns(entity, List.of(path));
    assignments.put(path, value);
    return this;
  }

  public CassandraUpdateClause<T> where(Predicate... predicates) {
    where.addAll(Arrays.asList(predicates));
    return this;
  }

  /** Makes the update a lightweight transaction that only applies if the row exists. */
  public CassandraUpdateClause<T> ifExists() {
    this.ifExists = true;
    return this;
  }

  /** Makes the update a lightweight transaction that only applies if all conditions hold. */
  public CassandraUpdateClause<T> onlyIf(Predicate... predicates) {
    conditions.addAll(Arrays.asList(predicates));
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
    if (ifExists && !conditions.isEmpty()) {
      throw new IllegalStateException("IF EXISTS cannot be combined with IF conditions");
    }
    var predicate = ExpressionUtils.allOf(where);
    CqlStatements.requirePartitionKey(entity, predicate, "UPDATE");
    serializer.serializeUpdate(
        assignments, predicate, ifExists, ExpressionUtils.allOf(conditions), ttl, timestamp);
  }
}
