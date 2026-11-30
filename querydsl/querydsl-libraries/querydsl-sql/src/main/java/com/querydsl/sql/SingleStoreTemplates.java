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

import com.querydsl.core.types.Ops;
import java.sql.Types;

/** {@code SingleStoreTemplates} is an SQL dialect for SingleStore */
@Deprecated
public class SingleStoreTemplates extends MySQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final SingleStoreTemplates DEFAULT = new SingleStoreTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new SingleStoreTemplates(escape, quote);
      }
    };
  }

  public SingleStoreTemplates() {
    this('\\', false);
  }

  public SingleStoreTemplates(boolean quote) {
    this('\\', quote);
  }

  public SingleStoreTemplates(char escape, boolean quote) {
    super(Keywords.SINGLESTORE, escape, quote);
    if (escape != '\\') {
      throw new IllegalArgumentException(
          "SingleStore has no LIKE ... ESCAPE, only the backslash escape is supported");
    }
    setForShareSupported(false);
    add(SQLOps.UNION, "select * from ({0}\nunion\n{1}) as union_", Precedence.OR + 1);
    add(SQLOps.UNION_ALL, "select * from ({0}\nunion all\n{1}) as union_", Precedence.OR + 1);
    add(Ops.DateTimeOps.YEAR_WEEK, "cast(date_format({0},'%X%V') as signed)");
  }

  @Override
  public String serialize(String literal, int jdbcType) {
    return switch (jdbcType) {
      case Types.TIMESTAMP, TIMESTAMP_WITH_TIMEZONE -> "timestamp('" + literal + "')";
      case Types.DATE -> "date('" + literal + "')";
      case Types.TIME, TIME_WITH_TIMEZONE -> "time('" + literal + "')";
      default -> super.serialize(literal, jdbcType);
    };
  }
}
