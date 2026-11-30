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
package com.querydsl.sql.vector;

import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.SQLTemplates;

/**
 * {@code MySQLVectorTemplates} is a vector enabled SQL dialect for MySQL 9. It stores and reads
 * vectors, but has no distances, because MySQL Community has no distance function.
 */
public class MySQLVectorTemplates extends MySQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final MySQLVectorTemplates DEFAULT = new MySQLVectorTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new MySQLVectorTemplates(escape, quote);
      }
    };
  }

  public MySQLVectorTemplates() {
    this('\\', false);
  }

  public MySQLVectorTemplates(boolean quote) {
    this('\\', quote);
  }

  public MySQLVectorTemplates(char escape, boolean quote) {
    super(escape, quote);
    addCustomType(MySQLVectorType.DEFAULT);
    add(VectorOperatorSqlPatterns.createMySQLOperatorTemplates());
  }
}
