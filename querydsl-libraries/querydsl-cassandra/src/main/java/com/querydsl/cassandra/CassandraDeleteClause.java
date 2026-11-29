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
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A CQL {@code DELETE} of rows, or of some non-key columns when {@link #columns} is given. Every
 * partition key column must be restricted.
 *
 * @param <T> entity type
 */
public class CassandraDeleteClause<T> extends AbstractCassandraClause<CassandraDeleteClause<T>> {

  private final List<Path<?>> columns = new ArrayList<>();

  private final List<Predicate> where = new ArrayList<>();

  private final List<Predicate> conditions = new ArrayList<>();

  private boolean ifExists;

  public CassandraDeleteClause(@Nullable CqlSession session, CqlEntityPathBase<T> entity) {
    this(session, CqlTemplates.DEFAULT, entity);
  }

  public CassandraDeleteClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<T> entity) {
    super(session, templates, entity);
  }

  /** Deletes only these columns instead of the whole row. */
  public CassandraDeleteClause<T> columns(Path<?>... paths) {
    var list = Arrays.asList(paths);
    CqlStatements.rejectPrimaryKeyColumns(entity, list);
    columns.addAll(list);
    return this;
  }

  public CassandraDeleteClause<T> where(Predicate... predicates) {
    where.addAll(Arrays.asList(predicates));
    return this;
  }

  /** Makes the delete a lightweight transaction that only applies if the row exists. */
  public CassandraDeleteClause<T> ifExists() {
    this.ifExists = true;
    return this;
  }

  /** Makes the delete a lightweight transaction that only applies if all conditions hold. */
  public CassandraDeleteClause<T> onlyIf(Predicate... predicates) {
    conditions.addAll(Arrays.asList(predicates));
    return this;
  }

  @Override
  void serialize(CqlSerializer serializer) {
    if (ifExists && !conditions.isEmpty()) {
      throw new IllegalStateException("IF EXISTS cannot be combined with IF conditions");
    }
    var predicate = ExpressionUtils.allOf(where);
    CqlStatements.requirePartitionKey(entity, predicate, "DELETE");
    serializer.serializeDelete(
        columns, predicate, ifExists, ExpressionUtils.allOf(conditions), timestamp);
  }
}
