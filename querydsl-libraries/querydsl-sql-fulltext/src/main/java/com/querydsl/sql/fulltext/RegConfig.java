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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import java.util.regex.Pattern;

/**
 * A PostgreSQL text search configuration name, written into the statement as a literal so that
 * queries can use expression indexes
 */
final class RegConfig {

  private static final Pattern NAME =
      Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?");

  private RegConfig() {}

  static Expression<Object> literal(String config) {
    if (config == null || !NAME.matcher(config).matches()) {
      throw new IllegalArgumentException("Invalid text search configuration name: " + config);
    }
    return Expressions.template(Object.class, "'" + config + "'::regconfig");
  }
}
