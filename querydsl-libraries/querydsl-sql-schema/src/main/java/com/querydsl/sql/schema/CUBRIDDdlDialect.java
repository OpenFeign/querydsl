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

import com.querydsl.sql.CUBRIDTemplates;
import com.querydsl.sql.SQLTemplates;

class CUBRIDDdlDialect implements DdlDialect {

  @Override
  public String name() {
    return "CUBRID";
  }

  @Override
  public SQLTemplates templates() {
    return CUBRIDTemplates.DEFAULT;
  }

  @Override
  public String typeName(StandardType type, int size, int digits) {
    return switch (type) {
      case SMALLINT -> "smallint";
      case INTEGER -> "integer";
      case BIGINT -> "bigint";
      case DECIMAL -> size > 0 ? "numeric(" + size + ", " + digits + ")" : "numeric(38, 10)";
      case REAL -> "float";
      case DOUBLE -> "double";
      case BOOLEAN -> "numeric(1, 0)";
      case CHAR -> "char(" + Math.max(size, 1) + ")";
      case VARCHAR -> size > 0 ? "varchar(" + size + ")" : "string";
      case TEXT -> "string";
      case DATE -> "date";
      case TIME -> "time";
      case TIMESTAMP -> "datetime";
      case TIMESTAMP_WITH_TIME_ZONE -> "datetimetz";
      case UUID -> "char(36)";
      case BYTES -> "blob";
    };
  }

  @Override
  public String identityColumn(String typeName) {
    return typeName + " auto_increment";
  }

  @Override
  public String foreignKeyAction(ForeignKeyAction action) {
    if (action == ForeignKeyAction.SET_DEFAULT) {
      throw new UnsupportedDdlException(this, "on delete set default");
    }
    return action.sql();
  }

  @Override
  public String onUpdateAction(ForeignKeyAction action) {
    if (action == ForeignKeyAction.CASCADE || action == ForeignKeyAction.SET_DEFAULT) {
      throw new UnsupportedDdlException(this, "on update " + action.sql());
    }
    return action.sql();
  }

  @Override
  public boolean supportsPartialIndexes() {
    return false;
  }

  @Override
  public boolean supportsCheckConstraints() {
    return false;
  }
}
