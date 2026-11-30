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

import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import java.io.Serializable;

/**
 * The type of a declared column: how to create its query path and how to spell it in DDL.
 *
 * @param <P> path type created for the column
 */
public interface ColumnType<P extends Path<?>> extends Serializable {

  P createPath(PathMetadata metadata);

  int getJdbcType();

  default int getSize() {
    return 0;
  }

  default int getDigits() {
    return 0;
  }

  /**
   * @throws UnsupportedDdlException if the dialect has no equivalent type
   */
  String getDdlTypeName(DdlDialect dialect);
}
