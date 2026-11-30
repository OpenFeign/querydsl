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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** The DDL facts a {@link Table} declares beyond the column metadata of a Q-class. */
public final class TableDeclaration implements Serializable {

  @Serial private static final long serialVersionUID = -5306880569446224577L;

  private final Map<String, DeclaredColumn> columns = new LinkedHashMap<>();

  @Nullable private String primaryKeyName;

  private final List<DeclaredForeignKey> foreignKeys = new ArrayList<>();

  private final List<DeclaredIndex> indexes = new ArrayList<>();

  private final List<DeclaredCheck> checks = new ArrayList<>();

  TableDeclaration() {}

  void addColumn(String columnName, DeclaredColumn column) {
    columns.put(columnName, column);
  }

  void setPrimaryKeyName(@Nullable String name) {
    primaryKeyName = name;
  }

  void addForeignKey(DeclaredForeignKey foreignKey) {
    foreignKeys.add(foreignKey);
  }

  void addIndex(DeclaredIndex index) {
    indexes.add(index);
  }

  void addCheck(DeclaredCheck check) {
    checks.add(check);
  }

  /** Declared columns keyed by column name, in declaration order. */
  public Map<String, DeclaredColumn> getColumns() {
    return Collections.unmodifiableMap(columns);
  }

  @Nullable
  public String getPrimaryKeyName() {
    return primaryKeyName;
  }

  public List<DeclaredForeignKey> getForeignKeys() {
    return Collections.unmodifiableList(foreignKeys);
  }

  public List<DeclaredIndex> getIndexes() {
    return Collections.unmodifiableList(indexes);
  }

  public List<DeclaredCheck> getChecks() {
    return Collections.unmodifiableList(checks);
  }
}
