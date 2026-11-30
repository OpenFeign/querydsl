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

import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.SQLTemplates;

class MySQLDdlDialect implements DdlDialect {

  @Override
  public String getName() {
    return "MYSQL";
  }

  @Override
  public SQLTemplates getDefaultTemplates() {
    return MySQLTemplates.DEFAULT;
  }

  @Override
  public String renderTypeName(PortableSqlType type, int size, int digits) {
    return switch (type) {
      case SMALLINT -> "smallint";
      case INTEGER -> "int";
      case BIGINT -> "bigint";
      case DECIMAL -> size > 0 ? "decimal(" + size + ", " + digits + ")" : "decimal(65, 30)";
      case REAL -> "float";
      case DOUBLE -> "double";
      case BOOLEAN -> "boolean";
      case CHAR -> "char(" + Math.max(size, 1) + ")";
      case VARCHAR -> {
        if (size <= 0) {
          throw new UnsupportedDdlException(this, "varchar without a length");
        }
        yield "varchar(" + size + ")";
      }
      case TEXT -> "longtext";
      case DATE -> "date";
      case TIME -> "time(6)";
      case TIMESTAMP -> "datetime(6)";
      case TIMESTAMP_WITH_TIME_ZONE ->
          throw new UnsupportedDdlException(this, "timestamp with time zone");
      case UUID -> uuidTypeName();
      case BYTES -> "longblob";
    };
  }

  String uuidTypeName() {
    return "char(36)";
  }

  @Override
  public String appendIdentityClause(String typeName) {
    return typeName + " auto_increment";
  }

  @Override
  public String renderForeignKeyAction(ForeignKeyAction action) {
    if (action == ForeignKeyAction.SET_DEFAULT) {
      throw new UnsupportedDdlException(this, "on delete/update set default");
    }
    return action.toSql();
  }

  @Override
  public boolean supportsPartialIndexes() {
    return false;
  }

  @Override
  public String renderDefaultExpression(String sql) {
    return "(" + sql + ")";
  }
}
