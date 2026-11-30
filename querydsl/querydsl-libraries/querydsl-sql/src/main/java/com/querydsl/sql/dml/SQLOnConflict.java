/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.sql.dml;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** The {@code ON CONFLICT} part of an INSERT statement, as supported by PostgreSQL and SQLite. */
@Deprecated
public final class SQLOnConflict<C extends AbstractSQLInsertClause<C>> {

  public enum Action {
    NOTHING,
    UPDATE
  }

  private final C insert;

  private final List<Path<?>> targetColumns;

  @Nullable private final String constraint;

  @Nullable private Predicate targetWhere;

  private Action action = Action.NOTHING;

  private final Map<Path<?>, Expression<?>> updates = new LinkedHashMap<>();

  @Nullable private Predicate updateWhere;

  SQLOnConflict(C insert, List<Path<?>> targetColumns, @Nullable String constraint) {
    this.insert = insert;
    this.targetColumns = Collections.unmodifiableList(targetColumns);
    this.constraint = constraint;
  }

  /** Target a partial unique index; constants render as literals so the index can be matched. */
  public SQLOnConflict<C> where(Predicate... conditions) {
    if (constraint != null) {
      throw new IllegalStateException(
          "ON CONFLICT ON CONSTRAINT does not accept an index predicate");
    }
    if (targetColumns.isEmpty()) {
      throw new IllegalStateException("An index predicate requires conflict target columns");
    }
    targetWhere = and(targetWhere, conditions);
    return this;
  }

  public C doNothing() {
    action = Action.NOTHING;
    updates.clear();
    updateWhere = null;
    return insert.setOnConflict(this);
  }

  public SQLOnConflictUpdate<C> doUpdate() {
    action = Action.UPDATE;
    insert.setOnConflict(this);
    return new SQLOnConflictUpdate<>(this);
  }

  C getInsert() {
    return insert;
  }

  void addUpdate(Path<?> path, Expression<?> value) {
    updates.put(path, value);
  }

  void addUpdateWhere(Predicate... conditions) {
    updateWhere = and(updateWhere, conditions);
  }

  public List<Path<?>> getTargetColumns() {
    return targetColumns;
  }

  @Nullable
  public String getConstraint() {
    return constraint;
  }

  @Nullable
  public Predicate getTargetWhere() {
    return targetWhere;
  }

  public Action getAction() {
    return action;
  }

  public Map<Path<?>, Expression<?>> getUpdates() {
    return Collections.unmodifiableMap(updates);
  }

  @Nullable
  public Predicate getUpdateWhere() {
    return updateWhere;
  }

  private static Predicate and(@Nullable Predicate current, Predicate... conditions) {
    return ExpressionUtils.allOf(current, ExpressionUtils.allOf(conditions));
  }
}
