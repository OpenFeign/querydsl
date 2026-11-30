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
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** The database a schema is rendered for. */
public interface DdlDialect {

  DdlDialect POSTGRESQL = new PostgreSQLDdlDialect();

  DdlDialect MYSQL = new MySQLDdlDialect();

  DdlDialect MARIADB = new MariaDBDdlDialect();

  DdlDialect H2 = new H2DdlDialect();

  DdlDialect HSQLDB = new HSQLDBDdlDialect();

  DdlDialect DERBY = new DerbyDdlDialect();

  DdlDialect SQLITE = new SQLiteDdlDialect();

  DdlDialect TURSO = new TursoDdlDialect();

  DdlDialect DUCKDB = new DuckDBDdlDialect();

  DdlDialect SQLSERVER = new SQLServerDdlDialect();

  DdlDialect ORACLE = new OracleDdlDialect();

  DdlDialect DB2 = new DB2DdlDialect();

  DdlDialect COCKROACHDB = new CockroachDBDdlDialect();

  DdlDialect SINGLESTORE = new SingleStoreDdlDialect();

  DdlDialect FIREBIRD = new FirebirdDdlDialect();

  DdlDialect CUBRID = new CUBRIDDdlDialect();

  static List<DdlDialect> values() {
    return List.of(
        POSTGRESQL,
        MYSQL,
        MARIADB,
        H2,
        HSQLDB,
        DERBY,
        SQLITE,
        TURSO,
        DUCKDB,
        SQLSERVER,
        ORACLE,
        DB2,
        COCKROACHDB,
        SINGLESTORE,
        FIREBIRD,
        CUBRID);
  }

  static DdlDialect named(String name) {
    for (DdlDialect dialect : values()) {
      if (dialect.name().equalsIgnoreCase(name)) {
        return dialect;
      }
    }
    throw new IllegalArgumentException(
        "Unknown dialect "
            + name
            + ", expected one of "
            + values().stream().map(DdlDialect::name).toList());
  }

  String name();

  /** Templates used for identifiers and expressions when no configuration is given. */
  SQLTemplates templates();

  /**
   * @throws UnsupportedDdlException if the dialect has no equivalent type
   */
  String typeName(StandardType type, int size, int digits);

  String identityColumn(String typeName);

  /** The on-delete action, or an empty string when it is the database default to omit. */
  default String foreignKeyAction(ForeignKeyAction action) {
    return action.sql();
  }

  default String onUpdateAction(ForeignKeyAction action) {
    return foreignKeyAction(action);
  }

  /** Foreign keys go inside {@code create table}, with tables created in dependency order. */
  default boolean inlineForeignKeys() {
    return false;
  }

  /** The identity column definition already declares the primary key. */
  default boolean identityIsPrimaryKey() {
    return false;
  }

  /**
   * Options of the unique index that replaces an inline {@code unique} on a nullable column, or
   * {@code null} when the database accepts the inline constraint.
   */
  @Nullable
  default String nullableUniqueIndexOptions() {
    return null;
  }

  /** Identity columns default to {@code nextval} of a sequence created with the table. */
  default boolean identityBySequence() {
    return false;
  }

  default boolean supportsPartialIndexes() {
    return true;
  }

  default boolean supportsForeignKeys() {
    return true;
  }

  default boolean supportsCheckConstraints() {
    return true;
  }

  default String defaultExpression(String sql) {
    return sql;
  }

  default String dropTable(String table) {
    return "drop table if exists " + table;
  }
}
