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

import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SQLiteTemplates;
import io.github.openfeign.querydsl.sql.json.types.JsonNodeType;

/** {@code SQLiteJsonTemplates} is a JSON enabled SQL dialect for SQLite 3.38 and later */
@Deprecated
public class SQLiteJsonTemplates extends SQLiteTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final SQLiteJsonTemplates DEFAULT = new SQLiteJsonTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new SQLiteJsonTemplates(escape, quote);
      }
    };
  }

  public SQLiteJsonTemplates() {
    this('\\', false);
  }

  public SQLiteJsonTemplates(boolean quote) {
    this('\\', quote);
  }

  public SQLiteJsonTemplates(char escape, boolean quote) {
    super(escape, quote);
    addCustomType(JsonNodeType.DEFAULT);
    add(JsonOperatorSqlPatterns.createSQLiteOperatorTemplates());
  }
}
