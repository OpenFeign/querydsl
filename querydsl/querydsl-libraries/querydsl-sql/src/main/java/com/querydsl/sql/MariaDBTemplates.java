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
package com.querydsl.sql;

/** {@code MariaDBTemplates} is an SQL dialect for MariaDB */
@Deprecated
public class MariaDBTemplates extends MySQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final MariaDBTemplates DEFAULT = new MariaDBTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new MariaDBTemplates(escape, quote);
      }
    };
  }

  public MariaDBTemplates() {
    this('\\', false);
  }

  public MariaDBTemplates(boolean quote) {
    this('\\', quote);
  }

  public MariaDBTemplates(char escape, boolean quote) {
    super(Keywords.MARIADB, escape, quote);
    setReturningSupported(DMLType.INSERT, DMLType.DELETE);
    setLateralSupported(false);
  }
}
