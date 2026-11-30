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
import java.io.Serializable;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** A foreign key resolved to the referenced table and its column names. */
public record ResolvedForeignKey(
    String name,
    List<String> columnNames,
    SchemaAndTable targetTable,
    List<String> targetColumnNames,
    @Nullable ForeignKeyAction onDelete,
    @Nullable ForeignKeyAction onUpdate)
    implements Serializable {

  public ResolvedForeignKey {
    columnNames = List.copyOf(columnNames);
    targetColumnNames = List.copyOf(targetColumnNames);
  }
}
