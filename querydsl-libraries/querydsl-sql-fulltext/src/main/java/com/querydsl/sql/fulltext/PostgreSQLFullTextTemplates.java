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

import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLTemplates;

/** {@code PostgreSQLFullTextTemplates} is a full-text search enabled SQL dialect for PostgreSQL */
public class PostgreSQLFullTextTemplates extends PostgreSQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final PostgreSQLFullTextTemplates DEFAULT = new PostgreSQLFullTextTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new PostgreSQLFullTextTemplates(escape, quote);
      }
    };
  }

  public PostgreSQLFullTextTemplates() {
    this('\\', false);
  }

  public PostgreSQLFullTextTemplates(boolean quote) {
    this('\\', quote);
  }

  public PostgreSQLFullTextTemplates(char escape, boolean quote) {
    super(escape, quote);
    addCustomType(TsVectorType.DEFAULT);
    add(FullTextSqlPatterns.createPostgreSQLOperatorTemplates());
  }
}
