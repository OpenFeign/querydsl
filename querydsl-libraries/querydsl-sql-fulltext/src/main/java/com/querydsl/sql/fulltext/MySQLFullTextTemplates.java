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

import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.SQLTemplates;

/** {@code MySQLFullTextTemplates} is a full-text search enabled SQL dialect for MySQL */
public class MySQLFullTextTemplates extends MySQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final MySQLFullTextTemplates DEFAULT = new MySQLFullTextTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new MySQLFullTextTemplates(escape, quote);
      }
    };
  }

  public MySQLFullTextTemplates() {
    this('\\', false);
  }

  public MySQLFullTextTemplates(boolean quote) {
    this('\\', quote);
  }

  public MySQLFullTextTemplates(char escape, boolean quote) {
    super(escape, quote);
    add(FullTextSqlPatterns.createMySQLOperatorTemplates());
  }
}
