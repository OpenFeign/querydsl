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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A CQL {@code DELETE} of rows, or of some non-key columns when {@link #deleteColumns} is given.
 * Every partition key column must be restricted.
 *
 * @param <T> entity type
 */
public class CassandraDeleteClause<T> extends AbstractConditionalClause<CassandraDeleteClause<T>> {

  private final List<Path<?>> columnsToDelete = new ArrayList<>();

  public CassandraDeleteClause(@Nullable CqlSession session, CqlEntityPathBase<T> entity) {
    this(session, CqlTemplates.DEFAULT, entity);
  }

  public CassandraDeleteClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<T> entity) {
    super(session, templates, entity);
  }

  /** Deletes only these columns instead of the whole row. */
  public CassandraDeleteClause<T> deleteColumns(Path<?>... paths) {
    var columns = Arrays.asList(paths);
    entity.requireNonKeyColumns(columns, "deleted");
    columnsToDelete.addAll(columns);
    return this;
  }

  @Override
  void serialize(CqlSerializer serializer) {
    var wherePredicate = requireWherePredicate("DELETE");
    serializer.append("delete");
    if (!columnsToDelete.isEmpty()) {
      serializer.append(" ").handle(", ", columnsToDelete);
    }
    serializer.append(" from ");
    serializer.appendTableName();
    serializer.appendUsingClause(null, timestamp);
    serializer.appendWhereClause(wherePredicate);
    serializer.appendIfClause(ifClause);
  }
}
