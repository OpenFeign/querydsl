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
package com.querydsl.sql.fulltext;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.IndexMethod;
import com.querydsl.sql.schema.UnsupportedDdlException;

/**
 * Full-text index: GIN over a {@code tsvector} column on PostgreSQL, {@code fulltext} over text
 * columns on MySQL and MariaDB.
 */
public enum FullTextIndexMethod implements IndexMethod {
  FULL_TEXT;

  @Override
  public String renderIndexKind(DdlDialect dialect) {
    return switch (dialect.getName()) {
      case "POSTGRESQL", "COCKROACHDB" -> "";
      case "MYSQL", "MARIADB" -> "fulltext";
      default -> throw new UnsupportedDdlException(dialect, "full-text indexes");
    };
  }

  @Override
  public String renderAccessMethod(DdlDialect dialect) {
    return switch (dialect.getName()) {
      case "POSTGRESQL", "COCKROACHDB" -> "gin";
      default -> "";
    };
  }
}
