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

import com.querydsl.sql.H2Templates;
import com.querydsl.sql.SQLTemplates;
import io.github.openfeign.querydsl.sql.json.types.JsonNodeType;

/** {@code H2JsonTemplates} is a JSON enabled SQL dialect for H2 2.x */
@Deprecated
public class H2JsonTemplates extends H2Templates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final H2JsonTemplates DEFAULT = new H2JsonTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new H2JsonTemplates(escape, quote);
      }
    };
  }

  public H2JsonTemplates() {
    this('\\', false);
  }

  public H2JsonTemplates(boolean quote) {
    this('\\', quote);
  }

  public H2JsonTemplates(char escape, boolean quote) {
    super(escape, quote);
    addCustomType(JsonNodeType.H2);
    add(JsonOperatorSqlPatterns.createH2OperatorTemplates());
  }
}
