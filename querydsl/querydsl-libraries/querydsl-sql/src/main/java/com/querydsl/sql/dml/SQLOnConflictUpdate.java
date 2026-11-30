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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.sql.SQLBindings;
import com.querydsl.sql.SQLExpressions;
import com.querydsl.sql.types.Null;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * {@code ON CONFLICT ... DO UPDATE}: plain columns denote the existing row, {@link
 * SQLExpressions#excluded(Path)} the row proposed for insertion.
 */
@Deprecated
public final class SQLOnConflictUpdate<C extends AbstractSQLInsertClause<C>> {

  private final SQLOnConflict<C> onConflict;

  SQLOnConflictUpdate(SQLOnConflict<C> onConflict) {
    this.onConflict = onConflict;
  }

  public <T> SQLOnConflictUpdate<C> set(Path<T> path, @Nullable T value) {
    if (value instanceof Expression<?> expression) {
      onConflict.addUpdate(path, expression);
    } else if (value != null) {
      onConflict.addUpdate(path, ConstantImpl.create(value));
    } else {
      onConflict.addUpdate(path, Null.CONSTANT);
    }
    return this;
  }

  public <T> SQLOnConflictUpdate<C> set(Path<T> path, Expression<? extends T> expression) {
    onConflict.addUpdate(path, expression);
    return this;
  }

  public <T> SQLOnConflictUpdate<C> setNull(Path<T> path) {
    onConflict.addUpdate(path, Null.CONSTANT);
    return this;
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  public SQLOnConflictUpdate<C> setExcluded(Path<?>... columns) {
    for (Path column : columns) {
      onConflict.addUpdate(column, SQLExpressions.excluded(column));
    }
    return this;
  }

  public SQLOnConflictUpdate<C> where(Predicate... conditions) {
    onConflict.addUpdateWhere(conditions);
    return this;
  }

  /** Return to the insert clause, for example to add batches or to execute with keys. */
  public C end() {
    return onConflict.getInsert();
  }

  public long execute() {
    return end().execute();
  }

  public List<SQLBindings> getSQL() {
    return end().getSQL();
  }

  @Override
  public String toString() {
    return end().toString();
  }
}
