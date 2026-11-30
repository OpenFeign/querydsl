/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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

import com.querydsl.core.types.Operator;
import java.util.HashMap;
import java.util.Map;

/** JSON operator templates for each database. A missing operator fails at serialization. */
@Deprecated
public final class JsonOperatorSqlPatterns {

  private static final String PG_ROW_VALUE = "jsonb_path_query_first(jt_row.v, {1s}) #>> '{}'";

  private JsonOperatorSqlPatterns() {}

  public static Map<Operator, String> createPostgreSQLOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.GET_KEY, "({0} -> {1})");
    operatorTemplates.put(JsonOps.GET_INDEX, "({0} -> {1})");
    operatorTemplates.put(JsonOps.GET_PATH, "jsonb_path_query_first(cast({0} as jsonb), {1s})");
    operatorTemplates.put(JsonOps.GET_KEY_TEXT, "({0} ->> {1})");
    operatorTemplates.put(JsonOps.GET_INDEX_TEXT, "({0} ->> {1})");
    operatorTemplates.put(
        JsonOps.GET_PATH_TEXT, "(jsonb_path_query_first(cast({0} as jsonb), {1s}) #>> '{}')");
    operatorTemplates.put(JsonOps.CONTAINS, "(cast({0} as jsonb) @> cast({1} as jsonb))");
    operatorTemplates.put(JsonOps.HAS_KEY, "(cast({0} as jsonb) ?? {1})");
    operatorTemplates.put(JsonOps.HAS_PATH, "jsonb_path_exists(cast({0} as jsonb), {1s})");
    operatorTemplates.put(JsonOps.OBJECT, "jsonb_build_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0}, {1}");
    operatorTemplates.put(JsonOps.ARRAY, "jsonb_build_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "jsonb_agg({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "jsonb_object_agg({0})");
    operatorTemplates.put(
        JsonOps.TABLE,
        "lateral (select {3} from jsonb_path_query(cast({0} as jsonb), {1s}) as jt_row(v)) as {4}");
    operatorTemplates.put(JsonOps.TABLE_JOIN, ", ");
    operatorTemplates.put(JsonOps.TABLE_COLUMN_STRING, "(" + PG_ROW_VALUE + ") as {0}");
    operatorTemplates.put(JsonOps.TABLE_COLUMN_INTEGER, pgColumn("integer"));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_LONG, pgColumn("bigint"));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_DOUBLE, pgColumn("double precision"));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_DECIMAL, pgColumn("numeric"));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_BOOLEAN, pgColumn("boolean"));
    return operatorTemplates;
  }

  public static Map<Operator, String> createMySQLOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.GET_KEY, "json_extract({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX, "json_extract({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_PATH, "json_extract({0}, {1s})");
    operatorTemplates.put(JsonOps.GET_KEY_TEXT, "json_unquote(json_extract({0}, {2s}))");
    operatorTemplates.put(JsonOps.GET_INDEX_TEXT, "json_unquote(json_extract({0}, {2s}))");
    operatorTemplates.put(JsonOps.GET_PATH_TEXT, "json_unquote(json_extract({0}, {1s}))");
    operatorTemplates.put(JsonOps.CONTAINS, "json_contains({0}, {1})");
    operatorTemplates.put(JsonOps.HAS_KEY, "json_contains_path({0}, 'one', {2s})");
    operatorTemplates.put(JsonOps.HAS_PATH, "json_contains_path({0}, 'one', {1s})");
    operatorTemplates.put(JsonOps.OBJECT, "json_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0}, {1}");
    operatorTemplates.put(JsonOps.ARRAY, "json_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "json_arrayagg({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "json_objectagg({0})");
    operatorTemplates.put(JsonOps.TABLE, "json_table({0}, {1s} columns ({3})) as {4}");
    operatorTemplates.put(JsonOps.TABLE_JOIN, ", ");
    putTableColumns(
        operatorTemplates,
        "{0} %s path {1s}",
        "varchar(4000)",
        "int",
        "bigint",
        "double",
        "decimal(38,10)",
        "boolean");
    return operatorTemplates;
  }

  public static Map<Operator, String> createMariaDBOperatorTemplates() {
    return createMySQLOperatorTemplates();
  }

  public static Map<Operator, String> createOracleOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.GET_KEY, "json_query({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX, "json_query({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_PATH, "json_query({0}, {1s})");
    operatorTemplates.put(JsonOps.GET_KEY_TEXT, "json_value({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX_TEXT, "json_value({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_PATH_TEXT, "json_value({0}, {1s})");
    operatorTemplates.put(JsonOps.HAS_KEY, "json_exists({0}, {2s})");
    operatorTemplates.put(JsonOps.HAS_PATH, "json_exists({0}, {1s})");
    operatorTemplates.put(JsonOps.OBJECT, "json_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0} value {1}");
    operatorTemplates.put(JsonOps.ARRAY, "json_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "json_arrayagg({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "json_objectagg({0})");
    operatorTemplates.put(JsonOps.TABLE, "json_table({0}, {1s} columns ({3})) {4}");
    operatorTemplates.put(JsonOps.TABLE_JOIN, ", ");
    putTableColumns(
        operatorTemplates,
        "{0} %s path {1s}",
        "varchar2(4000)",
        "number(10)",
        "number(19)",
        "binary_double",
        "number",
        "boolean");
    return operatorTemplates;
  }

  /** {@code JSON_QUERY} returns null for scalars, and JSON_CONTAINS is still in preview */
  public static Map<Operator, String> createSQLServerOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.GET_KEY, "json_query({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX, "json_query({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_PATH, "json_query({0}, {1s})");
    operatorTemplates.put(JsonOps.GET_KEY_TEXT, "json_value({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX_TEXT, "json_value({0}, {2s})");
    operatorTemplates.put(JsonOps.GET_PATH_TEXT, "json_value({0}, {1s})");
    operatorTemplates.put(JsonOps.HAS_KEY, "(json_path_exists({0}, {2s}) = 1)");
    operatorTemplates.put(JsonOps.HAS_PATH, "(json_path_exists({0}, {1s}) = 1)");
    operatorTemplates.put(JsonOps.OBJECT, "json_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0}:{1}");
    operatorTemplates.put(JsonOps.ARRAY, "json_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "json_arrayagg({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "json_objectagg({0})");
    operatorTemplates.put(JsonOps.TABLE, "openjson({0}, {2s}) with ({3}) as {4}");
    operatorTemplates.put(JsonOps.TABLE_JOIN, "\ncross apply ");
    putTableColumns(
        operatorTemplates,
        "{0} %s {1s}",
        "nvarchar(4000)",
        "int",
        "bigint",
        "float",
        "decimal(38,10)",
        "bit");
    return operatorTemplates;
  }

  public static Map<Operator, String> createH2OperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.OBJECT, "json_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0} value {1}");
    operatorTemplates.put(JsonOps.ARRAY, "json_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "json_arrayagg({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "json_objectagg({0})");
    return operatorTemplates;
  }

  public static Map<Operator, String> createSQLiteOperatorTemplates() {
    Map<Operator, String> operatorTemplates = new HashMap<>();
    operatorTemplates.put(JsonOps.GET_KEY, "({0} -> {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX, "({0} -> {2s})");
    operatorTemplates.put(JsonOps.GET_PATH, "({0} -> {1s})");
    operatorTemplates.put(JsonOps.GET_KEY_TEXT, "({0} ->> {2s})");
    operatorTemplates.put(JsonOps.GET_INDEX_TEXT, "({0} ->> {2s})");
    operatorTemplates.put(JsonOps.GET_PATH_TEXT, "({0} ->> {1s})");
    operatorTemplates.put(JsonOps.HAS_KEY, "(json_type({0}, {2s}) is not null)");
    operatorTemplates.put(JsonOps.HAS_PATH, "(json_type({0}, {1s}) is not null)");
    operatorTemplates.put(JsonOps.OBJECT, "json_object({0})");
    operatorTemplates.put(JsonOps.ENTRY, "{0}, {1}");
    operatorTemplates.put(JsonOps.ARRAY, "json_array({0})");
    operatorTemplates.put(JsonOps.ARRAY_AGG, "json_group_array({0})");
    operatorTemplates.put(JsonOps.OBJECT_AGG, "json_group_object({0})");
    return operatorTemplates;
  }

  private static String pgColumn(String sqlType) {
    return "cast(" + PG_ROW_VALUE + " as " + sqlType + ") as {0}";
  }

  private static void putTableColumns(
      Map<Operator, String> operatorTemplates, String pattern, String... sqlTypes) {
    operatorTemplates.put(JsonOps.TABLE_COLUMN_STRING, pattern.formatted(sqlTypes[0]));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_INTEGER, pattern.formatted(sqlTypes[1]));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_LONG, pattern.formatted(sqlTypes[2]));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_DOUBLE, pattern.formatted(sqlTypes[3]));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_DECIMAL, pattern.formatted(sqlTypes[4]));
    operatorTemplates.put(JsonOps.TABLE_COLUMN_BOOLEAN, pattern.formatted(sqlTypes[5]));
  }
}
