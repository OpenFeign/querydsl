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

/** A foreign key resolved to the referenced table and its column names. */
public final class ForeignKeyModel implements Serializable {

  @Serial private static final long serialVersionUID = 3368512335286745270L;

  private final String name;

  private final List<String> columns;

  private final SchemaAndTable target;

  private final List<String> targetColumns;

  @Nullable private final ForeignKeyAction onDelete;

  @Nullable private final ForeignKeyAction onUpdate;

  ForeignKeyModel(
      String name,
      List<String> columns,
      SchemaAndTable target,
      List<String> targetColumns,
      @Nullable ForeignKeyAction onDelete,
      @Nullable ForeignKeyAction onUpdate) {
    this.name = name;
    this.columns = List.copyOf(columns);
    this.target = target;
    this.targetColumns = List.copyOf(targetColumns);
    this.onDelete = onDelete;
    this.onUpdate = onUpdate;
  }

  public String getName() {
    return name;
  }

  public List<String> getColumns() {
    return columns;
  }

  public SchemaAndTable getTarget() {
    return target;
  }

  public List<String> getTargetColumns() {
    return targetColumns;
  }

  @Nullable
  public ForeignKeyAction getOnDelete() {
    return onDelete;
  }

  @Nullable
  public ForeignKeyAction getOnUpdate() {
    return onUpdate;
  }
}
