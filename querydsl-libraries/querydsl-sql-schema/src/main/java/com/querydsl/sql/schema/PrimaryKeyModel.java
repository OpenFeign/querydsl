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
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** A primary key by column names; unnamed keys get the database's default name. */
public final class PrimaryKeyModel implements Serializable {

  @Serial private static final long serialVersionUID = -1203935718826391254L;

  @Nullable private final String name;

  private final List<String> columns;

  PrimaryKeyModel(@Nullable String name, List<String> columns) {
    this.name = name;
    this.columns = List.copyOf(columns);
  }

  @Nullable
  public String getName() {
    return name;
  }

  public List<String> getColumns() {
    return columns;
  }
}
