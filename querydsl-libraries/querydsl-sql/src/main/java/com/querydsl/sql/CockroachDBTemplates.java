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
package com.querydsl.sql;

import com.querydsl.core.types.Ops;

/**
 * {@code CockroachDBTemplates} is an SQL dialect for CockroachDB
 *
 * <p>tested with CockroachDB 26.2
 */
public class CockroachDBTemplates extends PostgreSQLTemplates {

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final CockroachDBTemplates DEFAULT = new CockroachDBTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new CockroachDBTemplates(escape, quote);
      }
    };
  }

  public CockroachDBTemplates() {
    this('\\', false);
  }

  public CockroachDBTemplates(boolean quote) {
    this('\\', quote);
  }

  public CockroachDBTemplates(char escape, boolean quote) {
    super(Keywords.COCKROACHDB, escape, quote);

    add(Ops.MathOps.SQRT, "sqrt(cast({0} as float8))");
    add(Ops.MathOps.POWER, "power(cast({0} as float8),cast({1} as float8))");

    var start = "cast({0} as timestamp)";
    var end = "cast({1} as timestamp)";
    var wholeMonths =
        ("((extract(year from %2$s) - extract(year from %1$s)) * 12"
                + " + extract(month from %2$s) - extract(month from %1$s))")
            .formatted(start, end);
    var monthsDiff =
        ("cast(%1$s - case when %1$s > 0 and %3$s < %2$s then 1"
                + " when %1$s < 0 and %3$s > %2$s then -1 else 0 end as int4)")
            .formatted(wholeMonths, timeOfMonth(start), timeOfMonth(end));
    var elapsedSeconds = "extract(epoch from (%2$s - %1$s))".formatted(start, end);

    add(Ops.DateTimeOps.DIFF_YEARS, "cast(trunc(" + monthsDiff + " / 12) as int4)");
    add(Ops.DateTimeOps.DIFF_MONTHS, monthsDiff);
    add(Ops.DateTimeOps.DIFF_HOURS, "cast(trunc(" + elapsedSeconds + " / 3600) as int4)");
    add(Ops.DateTimeOps.DIFF_MINUTES, "cast(trunc(" + elapsedSeconds + " / 60) as int4)");
    add(Ops.DateTimeOps.DIFF_SECONDS, "cast(trunc(" + elapsedSeconds + ") as int8)");
  }

  private static String timeOfMonth(String ts) {
    return ("(extract(day from %1$s) * 86400 + extract(hour from %1$s) * 3600"
            + " + extract(minute from %1$s) * 60 + extract(second from %1$s))")
        .formatted(ts);
  }
}
