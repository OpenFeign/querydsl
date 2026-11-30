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

import com.querydsl.sql.DuckDBTemplates;
import com.querydsl.sql.SQLTemplates;

class DuckDBDdlDialect implements DdlDialect {

  @Override
  public String getName() {
    return "DUCKDB";
  }

  @Override
  public SQLTemplates getDefaultTemplates() {
    return DuckDBTemplates.DEFAULT;
  }

  @Override
  public String renderTypeName(PortableSqlType type, int size, int digits) {
    return switch (type) {
      case SMALLINT -> "smallint";
      case INTEGER -> "integer";
      case BIGINT -> "bigint";
      case DECIMAL -> size > 0 ? "decimal(" + size + ", " + digits + ")" : "decimal(38, 10)";
      case REAL -> "real";
      case DOUBLE -> "double";
      case BOOLEAN -> "boolean";
      case CHAR, VARCHAR, TEXT -> "varchar";
      case DATE -> "date";
      case TIME -> "time";
      case TIMESTAMP -> "timestamp";
      case TIMESTAMP_WITH_TIME_ZONE -> "timestamp with time zone";
      case UUID -> "uuid";
      case BYTES -> "blob";
    };
  }

  @Override
  public String appendIdentityClause(String typeName) {
    return typeName;
  }

  @Override
  public boolean usesSequenceForIdentity() {
    return true;
  }

  @Override
  public boolean declaresForeignKeysInline() {
    return true;
  }

  @Override
  public String renderForeignKeyAction(ForeignKeyAction action) {
    if (action != ForeignKeyAction.NO_ACTION && action != ForeignKeyAction.RESTRICT) {
      throw new UnsupportedDdlException(this, "foreign key action " + action.toSql());
    }
    return action.toSql();
  }

  @Override
  public boolean supportsPartialIndexes() {
    return false;
  }
}
