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

import com.fasterxml.jackson.databind.JsonNode;
import com.querydsl.core.types.Operator;
import java.math.BigDecimal;

/** {@code JsonOps} provides {@link Operator} instances for JSON operations */
@Deprecated
public enum JsonOps implements Operator {
  GET_KEY(JsonNode.class),
  GET_INDEX(JsonNode.class),
  GET_PATH(JsonNode.class),
  GET_KEY_TEXT(String.class),
  GET_INDEX_TEXT(String.class),
  GET_PATH_TEXT(String.class),
  CONTAINS(Boolean.class),
  HAS_KEY(Boolean.class),
  HAS_PATH(Boolean.class),
  OBJECT(JsonNode.class),
  ARRAY(JsonNode.class),
  ENTRY(Object.class),
  ARRAY_AGG(JsonNode.class),
  OBJECT_AGG(JsonNode.class),
  TABLE(Object.class),
  TABLE_JOIN(Object.class),
  TABLE_COLUMN_STRING(String.class),
  TABLE_COLUMN_INTEGER(Integer.class),
  TABLE_COLUMN_LONG(Long.class),
  TABLE_COLUMN_DOUBLE(Double.class),
  TABLE_COLUMN_DECIMAL(BigDecimal.class),
  TABLE_COLUMN_BOOLEAN(Boolean.class);

  private final Class<?> type;

  JsonOps(Class<?> type) {
    this.type = type;
  }

  @Override
  public Class<?> getType() {
    return type;
  }

  @Override
  public String toString() {
    return "JSON " + name();
  }
}
