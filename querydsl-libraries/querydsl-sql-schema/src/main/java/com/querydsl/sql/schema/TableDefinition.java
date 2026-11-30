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
package com.querydsl.sql.schema;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** The DDL facts a {@link Table} declares beyond the column metadata of a Q-class. */
public final class TableDefinition implements Serializable {

  @Serial private static final long serialVersionUID = -5306880569446224577L;

  private final List<ColumnDefinition> columns = new ArrayList<>();

  @Nullable private String primaryKeyName;

  private final List<ForeignKeyDefinition> foreignKeys = new ArrayList<>();

  private final List<IndexDefinition> indexes = new ArrayList<>();

  private final List<CheckDefinition> checks = new ArrayList<>();

  TableDefinition() {}

  void addColumn(ColumnDefinition column) {
    columns.add(column);
  }

  void setPrimaryKeyName(@Nullable String name) {
    primaryKeyName = name;
  }

  void addForeignKey(ForeignKeyDefinition foreignKey) {
    foreignKeys.add(foreignKey);
  }

  void addIndex(IndexDefinition index) {
    indexes.add(index);
  }

  void addCheck(CheckDefinition check) {
    checks.add(check);
  }

  public List<ColumnDefinition> getColumns() {
    return Collections.unmodifiableList(columns);
  }

  @Nullable
  public String getPrimaryKeyName() {
    return primaryKeyName;
  }

  public List<ForeignKeyDefinition> getForeignKeys() {
    return Collections.unmodifiableList(foreignKeys);
  }

  public List<IndexDefinition> getIndexes() {
    return Collections.unmodifiableList(indexes);
  }

  public List<CheckDefinition> getChecks() {
    return Collections.unmodifiableList(checks);
  }
}
