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

import com.querydsl.sql.SQLServer2012Templates;
import com.querydsl.sql.SQLTemplates;

/** {@code SQLServerFullTextTemplates} is a full-text search enabled SQL dialect for SQL Server */
public class SQLServerFullTextTemplates extends SQLServer2012Templates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final SQLServerFullTextTemplates DEFAULT = new SQLServerFullTextTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new SQLServerFullTextTemplates(escape, quote);
      }
    };
  }

  public SQLServerFullTextTemplates() {
    this('\\', false);
  }

  public SQLServerFullTextTemplates(boolean quote) {
    this('\\', quote);
  }

  public SQLServerFullTextTemplates(char escape, boolean quote) {
    super(escape, quote);
    add(FullTextSqlPatterns.createSQLServerOperatorTemplates());
  }
}
