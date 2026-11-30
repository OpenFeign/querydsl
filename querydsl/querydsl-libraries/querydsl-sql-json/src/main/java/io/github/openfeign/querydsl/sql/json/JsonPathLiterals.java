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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import java.util.regex.Pattern;

/** Backslashes are rejected because string literals escape them differently per dialect */
@Deprecated
final class JsonPathLiterals {

  private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

  private JsonPathLiterals() {}

  static Expression<String> path(String path) {
    if (path == null || !path.startsWith("$")) {
      throw new IllegalArgumentException("SQL/JSON path must start with $: " + path);
    }
    if (path.indexOf('\\') >= 0) {
      throw new IllegalArgumentException("SQL/JSON path must not contain a backslash: " + path);
    }
    return ConstantImpl.create("'" + path.replace("'", "''") + "'");
  }

  static Expression<String> key(String key) {
    if (key == null || key.indexOf('"') >= 0) {
      throw new IllegalArgumentException("JSON key must not contain a double quote: " + key);
    }
    return path("$.\"" + key + "\"");
  }

  static Expression<String> index(int index) {
    if (index < 0) {
      throw new IllegalArgumentException("JSON array index must not be negative: " + index);
    }
    return path("$[" + index + "]");
  }

  static Expression<String> identifier(String name) {
    if (name == null || !IDENTIFIER.matcher(name).matches()) {
      throw new IllegalArgumentException("Not a plain SQL identifier: " + name);
    }
    return ConstantImpl.create(name);
  }
}
