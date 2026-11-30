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
package io.github.openfeign.querydsl.sql.json;

import com.querydsl.core.types.PathMetadata;
import com.querydsl.sql.schema.ColumnType;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.UnsupportedDdlException;
import java.io.Serial;
import java.sql.Types;

/** JSON column types for {@code querydsl-sql-schema} tables. */
public final class JsonColumnTypes {

  private JsonColumnTypes() {}

  /** JSON stored as text where the database distinguishes ({@code json} on PostgreSQL). */
  public static ColumnType<JsonPath> json() {
    return new JsonColumnType(false);
  }

  /** JSON stored in binary form where the database distinguishes ({@code jsonb} on PostgreSQL). */
  public static ColumnType<JsonPath> jsonb() {
    return new JsonColumnType(true);
  }

  private static final class JsonColumnType implements ColumnType<JsonPath> {

    @Serial private static final long serialVersionUID = -4106734512285385937L;

    private final boolean binary;

    private JsonColumnType(boolean binary) {
      this.binary = binary;
    }

    @Override
    public JsonPath createPath(PathMetadata metadata) {
      return new JsonPath(metadata);
    }

    @Override
    public int getJdbcType() {
      return Types.OTHER;
    }

    @Override
    public String getDdlTypeName(DdlDialect dialect) {
      return switch (dialect.getName()) {
        case "POSTGRESQL" -> binary ? "jsonb" : "json";
        case "COCKROACHDB" -> "jsonb";
        case "MYSQL", "MARIADB", "H2", "DUCKDB", "SQLSERVER", "ORACLE", "SINGLESTORE" -> "json";
        case "SQLITE", "TURSO" -> "text";
        default -> throw new UnsupportedDdlException(dialect, "json columns");
      };
    }
  }
}
