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

import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLTemplates;
import io.github.openfeign.querydsl.sql.json.types.JsonNodeType;

/** {@code PostgreSQLJsonTemplates} is a JSON enabled SQL dialect for PostgreSQL json and jsonb */
@Deprecated
public class PostgreSQLJsonTemplates extends PostgreSQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final PostgreSQLJsonTemplates DEFAULT = new PostgreSQLJsonTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new PostgreSQLJsonTemplates(escape, quote);
      }
    };
  }

  public PostgreSQLJsonTemplates() {
    this('\\', false);
  }

  public PostgreSQLJsonTemplates(boolean quote) {
    this('\\', quote);
  }

  public PostgreSQLJsonTemplates(char escape, boolean quote) {
    super(escape, quote);
    addCustomType(JsonNodeType.POSTGRESQL);
    add(JsonOperatorSqlPatterns.createPostgreSQLOperatorTemplates());
  }
}
