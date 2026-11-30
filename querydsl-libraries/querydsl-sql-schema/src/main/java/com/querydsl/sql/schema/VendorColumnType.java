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

import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.SimplePath;
import java.io.Serial;
import java.sql.Types;

final class VendorColumnType<T> implements ColumnType<SimplePath<T>> {

  @Serial private static final long serialVersionUID = -7745829047337960137L;

  private final String typeName;

  private final Class<T> javaType;

  VendorColumnType(String typeName, Class<T> javaType) {
    this.typeName = typeName;
    this.javaType = javaType;
  }

  @Override
  public SimplePath<T> createPath(PathMetadata metadata) {
    return Expressions.simplePath(javaType, metadata);
  }

  @Override
  public int getJdbcType() {
    return Types.OTHER;
  }

  @Override
  public String getDdlTypeName(DdlDialect dialect) {
    return typeName;
  }
}
