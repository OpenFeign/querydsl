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

import com.querydsl.sql.SQLServer2012Templates;
import com.querydsl.sql.SQLTemplates;

class SQLServerDdlDialect implements DdlDialect {

  @Override
  public String getName() {
    return "SQLSERVER";
  }

  @Override
  public SQLTemplates getDefaultTemplates() {
    return SQLServer2012Templates.DEFAULT;
  }

  @Override
  public String renderTypeName(PortableSqlType type, int size, int digits) {
    return switch (type) {
      case SMALLINT -> "smallint";
      case INTEGER -> "int";
      case BIGINT -> "bigint";
      case DECIMAL -> size > 0 ? "decimal(" + size + ", " + digits + ")" : "decimal(38, 10)";
      case REAL -> "real";
      case DOUBLE -> "float";
      case BOOLEAN -> "bit";
      case CHAR -> "nchar(" + Math.max(size, 1) + ")";
      case VARCHAR -> size > 0 && size <= 4000 ? "nvarchar(" + size + ")" : "nvarchar(max)";
      case TEXT -> "nvarchar(max)";
      case DATE -> "date";
      case TIME -> "time";
      case TIMESTAMP -> "datetime2";
      case TIMESTAMP_WITH_TIME_ZONE -> "datetimeoffset";
      case UUID -> "uniqueidentifier";
      case BYTES -> "varbinary(max)";
    };
  }

  @Override
  public String appendIdentityClause(String typeName) {
    return typeName + " identity(1, 1)";
  }

  @Override
  public String renderForeignKeyAction(ForeignKeyAction action) {
    if (action == ForeignKeyAction.RESTRICT) {
      throw new UnsupportedDdlException(this, "foreign key action restrict");
    }
    return action.toSql();
  }
}
