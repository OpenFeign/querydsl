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

/**
 * {@code CockroachDBTemplates} is an SQL dialect for CockroachDB
 *
 * <p>tested with CockroachDB 26.2
 */
@Deprecated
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

    var startTimestampSql = "cast({0} as timestamptz)";
    var endTimestampSql = "cast({1} as timestamptz)";
    var monthBoundariesCrossed =
        "((extract(year from "
            + endTimestampSql
            + ") - extract(year from "
            + startTimestampSql
            + ")) * 12 + extract(month from "
            + endTimestampSql
            + ") - extract(month from "
            + startTimestampSql
            + "))";
    var startSecondsIntoMonth = buildSecondsIntoMonthSql(startTimestampSql);
    var endSecondsIntoMonth = buildSecondsIntoMonthSql(endTimestampSql);
    var completedMonths =
        "("
            + monthBoundariesCrossed
            + " - case when "
            + monthBoundariesCrossed
            + " > 0 and "
            + endSecondsIntoMonth
            + " < "
            + startSecondsIntoMonth
            + " then 1 when "
            + monthBoundariesCrossed
            + " < 0 and "
            + endSecondsIntoMonth
            + " > "
            + startSecondsIntoMonth
            + " then -1 else 0 end)";
    var elapsedSeconds =
        "extract(epoch from (" + endTimestampSql + " - " + startTimestampSql + "))";

    add(Ops.DateTimeOps.DIFF_YEARS, "cast(trunc(" + completedMonths + " / 12) as int8)");
    add(Ops.DateTimeOps.DIFF_MONTHS, "cast(" + completedMonths + " as int8)");
    add(Ops.DateTimeOps.DIFF_HOURS, "cast(trunc(" + elapsedSeconds + " / 3600) as int8)");
    add(Ops.DateTimeOps.DIFF_MINUTES, "cast(trunc(" + elapsedSeconds + " / 60) as int8)");
    add(Ops.DateTimeOps.DIFF_SECONDS, "cast(trunc(" + elapsedSeconds + ") as int8)");
  }

  private static String buildSecondsIntoMonthSql(String timestampSql) {
    return "(extract(day from "
        + timestampSql
        + ") * 86400 + extract(hour from "
        + timestampSql
        + ") * 3600 + extract(minute from "
        + timestampSql
        + ") * 60 + extract(second from "
        + timestampSql
        + "))";
  }
}
