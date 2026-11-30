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

import com.querydsl.sql.RelationalPath;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A declared foreign key. The target is a table class plus property names on it; {@link
 * SchemaReader} resolves them to a table and column names.
 */
public final class ForeignKeyDefinition implements Serializable {

  @Serial private static final long serialVersionUID = 8817384302542163104L;

  private final String name;

  private final List<String> columns;

  private final Class<? extends RelationalPath<?>> target;

  private final List<String> targetProperties;

  @Nullable private final ForeignKeyAction onDelete;

  @Nullable private final ForeignKeyAction onUpdate;

  ForeignKeyDefinition(
      String name,
      List<String> columns,
      Class<? extends RelationalPath<?>> target,
      List<String> targetProperties,
      @Nullable ForeignKeyAction onDelete,
      @Nullable ForeignKeyAction onUpdate) {
    if (columns.size() != targetProperties.size()) {
      throw new IllegalArgumentException(
          "Foreign key "
              + name
              + " has "
              + columns.size()
              + " columns but references "
              + targetProperties.size());
    }
    this.name = name;
    this.columns = List.copyOf(columns);
    this.target = target;
    this.targetProperties = List.copyOf(targetProperties);
    this.onDelete = onDelete;
    this.onUpdate = onUpdate;
  }

  public String getName() {
    return name;
  }

  public List<String> getColumns() {
    return columns;
  }

  public Class<? extends RelationalPath<?>> getTarget() {
    return target;
  }

  public List<String> getTargetProperties() {
    return targetProperties;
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
