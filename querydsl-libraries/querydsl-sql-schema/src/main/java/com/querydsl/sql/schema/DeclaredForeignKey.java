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
import java.io.Serializable;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * A declared foreign key. The target is a table class plus property names on it; {@link
 * QueryTypeSchemaReader} resolves them to a table and column names.
 */
public record DeclaredForeignKey(
    String name,
    List<String> columnNames,
    Class<? extends RelationalPath<?>> targetTableClass,
    List<String> targetPropertyNames,
    @Nullable ForeignKeyAction onDelete,
    @Nullable ForeignKeyAction onUpdate)
    implements Serializable {

  public DeclaredForeignKey {
    if (columnNames.size() != targetPropertyNames.size()) {
      throw new IllegalArgumentException(
          "Foreign key "
              + name
              + " has "
              + columnNames.size()
              + " columns but references "
              + targetPropertyNames.size());
    }
    columnNames = List.copyOf(columnNames);
    targetPropertyNames = List.copyOf(targetPropertyNames);
  }
}
