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
package com.querydsl.sql.codegen;

import com.querydsl.codegen.utils.model.Type;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * Vendor column types for {@code export} with {@code schemaDsl}, keyed by the JDBC {@code
 * TYPE_NAME}. Extensions register the {@code ColumnType} expression of their module.
 */
public class SchemaTypeMappings {

  /**
   * @param pathType declared type of the generated field
   * @param columnTypesClass fully qualified class the expression calls
   * @param expression column type expression, where {@code {size}} is replaced by the column size
   */
  public record Mapping(Type pathType, String columnTypesClass, String expression) {}

  private final Map<String, Mapping> mappings = new HashMap<>();

  public void register(String typeName, Type pathType, String columnTypesClass, String expression) {
    mappings.put(
        typeName.toLowerCase(Locale.ROOT), new Mapping(pathType, columnTypesClass, expression));
  }

  @Nullable
  public Mapping get(String typeName) {
    return mappings.get(typeName.toLowerCase(Locale.ROOT));
  }
}
