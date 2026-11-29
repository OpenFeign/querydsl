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
package com.querydsl.cassandra.codegen;

import com.datastax.oss.driver.api.mapper.entity.naming.NamingConvention;

/** The built-in naming conventions of the DataStax mapper, applied the same way it applies them. */
final class CqlNaming {

  private CqlNaming() {}

  static String toCqlName(String javaName, NamingConvention convention) {
    return switch (convention) {
      case CASE_INSENSITIVE -> javaName;
      case EXACT_CASE -> quote(javaName);
      case LOWER_CAMEL_CASE ->
          quote(Character.toLowerCase(javaName.charAt(0)) + javaName.substring(1));
      case UPPER_CAMEL_CASE ->
          quote(Character.toUpperCase(javaName.charAt(0)) + javaName.substring(1));
      case SNAKE_CASE_INSENSITIVE -> toSnakeCase(javaName);
      case UPPER_SNAKE_CASE -> quote(toSnakeCase(javaName).toUpperCase());
      case UPPER_CASE -> quote(javaName.toUpperCase());
    };
  }

  private static String toSnakeCase(String javaName) {
    var snakeCased = new StringBuilder();
    for (var i = 0; i < javaName.length(); i++) {
      var c = javaName.charAt(i);
      if (Character.isUpperCase(c)) {
        if (i > 0) {
          snakeCased.append('_');
        }
        snakeCased.append(Character.toLowerCase(c));
      } else {
        snakeCased.append(c);
      }
    }
    return snakeCased.toString();
  }

  private static String quote(String name) {
    return '"' + name.replace("\"", "\"\"") + '"';
  }
}
