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

import com.querydsl.sql.SchemaAndTable;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** One table of a {@link SchemaModel}, independent of any dialect. */
public final class TableModel implements Serializable {

  @Serial private static final long serialVersionUID = -2717432532592331768L;

  private final SchemaAndTable schemaAndTable;

  private final List<ColumnDefinition> columns;

  @Nullable private final PrimaryKeyModel primaryKey;

  private final List<ForeignKeyModel> foreignKeys;

  private final List<IndexDefinition> indexes;

  private final List<CheckDefinition> checks;

  TableModel(
      SchemaAndTable schemaAndTable,
      List<ColumnDefinition> columns,
      @Nullable PrimaryKeyModel primaryKey,
      List<ForeignKeyModel> foreignKeys,
      List<IndexDefinition> indexes,
      List<CheckDefinition> checks) {
    this.schemaAndTable = schemaAndTable;
    this.columns = List.copyOf(columns);
    this.primaryKey = primaryKey;
    this.foreignKeys = List.copyOf(foreignKeys);
    this.indexes = List.copyOf(indexes);
    this.checks = List.copyOf(checks);
  }

  public SchemaAndTable getSchemaAndTable() {
    return schemaAndTable;
  }

  public List<ColumnDefinition> getColumns() {
    return columns;
  }

  @Nullable
  public PrimaryKeyModel getPrimaryKey() {
    return primaryKey;
  }

  public List<ForeignKeyModel> getForeignKeys() {
    return foreignKeys;
  }

  public List<IndexDefinition> getIndexes() {
    return indexes;
  }

  public List<CheckDefinition> getChecks() {
    return checks;
  }
}
