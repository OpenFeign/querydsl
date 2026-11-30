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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** Tables keyed by {@link SchemaAndTable}, in declaration order. */
public final class ResolvedSchema implements Serializable {

  @Serial private static final long serialVersionUID = 1729383458034519815L;

  private final Map<SchemaAndTable, ResolvedTable> tables = new LinkedHashMap<>();

  ResolvedSchema(List<ResolvedTable> tables) {
    for (ResolvedTable table : tables) {
      if (this.tables.putIfAbsent(table.schemaAndTable(), table) != null) {
        throw new IllegalArgumentException("Duplicate table " + table.schemaAndTable());
      }
    }
  }

  public List<ResolvedTable> getTables() {
    return List.copyOf(tables.values());
  }

  @Nullable
  public ResolvedTable getTable(SchemaAndTable schemaAndTable) {
    return tables.get(schemaAndTable);
  }
}
