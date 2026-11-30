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

import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SQLiteTemplates;

class SQLiteDdlDialect implements DdlDialect {

  @Override
  public String name() {
    return "SQLITE";
  }

  @Override
  public SQLTemplates templates() {
    return SQLiteTemplates.DEFAULT;
  }

  @Override
  public String typeName(StandardType type, int size, int digits) {
    return switch (type) {
      case SMALLINT -> "smallint";
      case INTEGER -> "integer";
      case BIGINT -> "bigint";
      case DECIMAL -> size > 0 ? "numeric(" + size + ", " + digits + ")" : "numeric";
      case REAL -> "real";
      case DOUBLE -> "double";
      case BOOLEAN -> "boolean";
      case CHAR -> "char(" + Math.max(size, 1) + ")";
      case VARCHAR -> size > 0 ? "varchar(" + size + ")" : "text";
      case TEXT -> "text";
      case DATE -> "date";
      case TIME -> "time";
      case TIMESTAMP -> "timestamp";
      case TIMESTAMP_WITH_TIME_ZONE ->
          throw new UnsupportedDdlException(this, "timestamp with time zone");
      case UUID -> "char(36)";
      case BYTES -> "blob";
    };
  }

  @Override
  public String identityColumn(String typeName) {
    return "integer primary key autoincrement";
  }

  @Override
  public boolean identityIsPrimaryKey() {
    return true;
  }

  @Override
  public boolean inlineForeignKeys() {
    return true;
  }

  @Override
  public String defaultExpression(String sql) {
    return "(" + sql + ")";
  }
}
