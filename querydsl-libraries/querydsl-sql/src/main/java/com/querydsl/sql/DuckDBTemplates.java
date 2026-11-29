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
import com.querydsl.sql.types.BigIntegerType;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * {@code DuckDBTemplates} is an SQL dialect for DuckDB
 *
 * <p>tested with DuckDB 2.0
 */
public class DuckDBTemplates extends SQLTemplates {

  private static final class HugeIntType extends BigIntegerType {

    @Override
    public BigInteger getValue(ResultSet rs, int startIndex) throws SQLException {
      var value = rs.getObject(startIndex);
      if (value == null || value instanceof BigInteger) {
        return (BigInteger) value;
      } else if (value instanceof BigDecimal decimal) {
        return decimal.toBigInteger();
      } else if (value instanceof Number number) {
        return BigInteger.valueOf(number.longValue());
      }
      return new BigInteger(value.toString());
    }

    @Override
    public void setValue(PreparedStatement st, int startIndex, BigInteger value)
        throws SQLException {
      if (value.bitLength() < 128) {
        st.setObject(startIndex, value);
      } else {
        st.setString(startIndex, value.toString());
      }
    }
  }

  @SuppressWarnings("FieldNameHidesFieldInSuperclass") // Intentional
  public static final DuckDBTemplates DEFAULT = new DuckDBTemplates();

  public static Builder builder() {
    return new Builder() {
      @Override
      protected SQLTemplates build(char escape, boolean quote) {
        return new DuckDBTemplates(escape, quote);
      }
    };
  }

  public DuckDBTemplates() {
    this('\\', false);
  }

  public DuckDBTemplates(boolean quote) {
    this('\\', quote);
  }

  public DuckDBTemplates(char escape, boolean quote) {
    super(Keywords.DUCKDB, "\"", escape, quote, false);
    setDummyTable(null);
    setCountDistinctMultipleColumns(true);
    setCountViaAnalytics(true);
    setDefaultValues("\ndefault values");
    setSupportsUnquotedReservedWordsAsIdentifier(true);
    setForShareSupported(false);
    addCustomType(new HugeIntType());

    setPrecedence(Precedence.COMPARISON - 3, Ops.IS_NULL, Ops.IS_NOT_NULL);
    setPrecedence(Precedence.COMPARISON - 2, Ops.CONCAT);
    setPrecedence(Precedence.COMPARISON - 1, Ops.IN);
    setPrecedence(Precedence.COMPARISON, Ops.BETWEEN);
    setPrecedence(Precedence.COMPARISON + 1, Ops.LIKE, Ops.LIKE_ESCAPE);
    setPrecedence(Precedence.COMPARISON + 2, Ops.LT, Ops.GT, Ops.LOE, Ops.GOE);
    setPrecedence(Precedence.COMPARISON + 3, Ops.EQ, Ops.EQ_IGNORE_CASE);

    setPrecedence(Precedence.COMPARISON + 1, OTHER_LIKE_CASES);

    add(Ops.MOD, "{0} % {1}", Precedence.ARITH_HIGH);

    // String
    add(Ops.MATCHES, "regexp_full_match({0},{1})");
    add(Ops.INDEX_OF, "strpos({0},{1})-1", Precedence.ARITH_LOW);
    add(
        Ops.INDEX_OF_2ARGS,
        "strpos(repeat('^',{2s}) || substr({0},{2+'1's}),{1})-1",
        Precedence.ARITH_LOW);
    add(Ops.StringOps.LOCATE, "strpos({1},{0})");
    add(Ops.StringOps.LOCATE2, "strpos(repeat('^',{2-'1's}) || substr({1},{2s}),{0})");
    add(Ops.StringOps.LPAD, "lpad({0},{1},' ')");
    add(Ops.StringOps.RPAD, "rpad({0},{1},' ')");
    add(SQLOps.GROUP_CONCAT, "string_agg({0},',')");
    add(SQLOps.GROUP_CONCAT2, "string_agg({0},{1})");

    add(Ops.LIKE_IC, "{0} ilike {1} escape '" + escape + "'");
    add(Ops.LIKE_ESCAPE_IC, "{0} ilike {1} escape '{2s}'");
    add(Ops.ENDS_WITH_IC, "{0} ilike {%1} escape '" + escape + "'");
    add(Ops.STARTS_WITH_IC, "{0} ilike {1%} escape '" + escape + "'");
    add(Ops.STRING_CONTAINS_IC, "{0} ilike {%1%} escape '" + escape + "'");

    // Number
    add(Ops.MathOps.RANDOM, "random()");
    add(Ops.MathOps.LN, "ln({0})");
    add(Ops.MathOps.LOG, "log({1s},{0s})");
    add(Ops.MathOps.COSH, "cosh({0})");
    add(Ops.MathOps.COTH, "(exp({0*'2'}) + 1) / (exp({0*'2'}) - 1)");
    add(Ops.MathOps.SINH, "sinh({0})");
    add(Ops.MathOps.TANH, "tanh({0})");

    // Date / time
    add(Ops.DateTimeOps.DAY_OF_MONTH, "cast(extract(day from {0}) as integer)");
    add(Ops.DateTimeOps.DAY_OF_WEEK, "cast(extract(dow from {0}) + 1 as integer)");
    add(Ops.DateTimeOps.DAY_OF_YEAR, "cast(extract(doy from {0}) as integer)");
    add(Ops.DateTimeOps.HOUR, "cast(extract(hour from {0}) as integer)");
    add(Ops.DateTimeOps.MINUTE, "cast(extract(minute from {0}) as integer)");
    add(Ops.DateTimeOps.MONTH, "cast(extract(month from {0}) as integer)");
    add(Ops.DateTimeOps.SECOND, "cast(extract(second from {0}) as integer)");
    add(Ops.DateTimeOps.WEEK, "cast(extract(week from {0}) as integer)");
    add(Ops.DateTimeOps.YEAR, "cast(extract(year from {0}) as integer)");
    add(
        Ops.DateTimeOps.YEAR_MONTH,
        "cast(extract(year from {0}) * 100 + extract(month from {0}) as integer)");
    add(
        Ops.DateTimeOps.YEAR_WEEK,
        "cast(extract(isoyear from {0}) * 100 + extract(week from {0}) as integer)");

    add(Ops.AggOps.BOOLEAN_ANY, "bool_or({0})", 0);
    add(Ops.AggOps.BOOLEAN_ALL, "bool_and({0})", 0);

    add(Ops.DateTimeOps.ADD_YEARS, "{0} + to_years({1})");
    add(Ops.DateTimeOps.ADD_MONTHS, "{0} + to_months({1})");
    add(Ops.DateTimeOps.ADD_WEEKS, "{0} + to_weeks({1})");
    add(Ops.DateTimeOps.ADD_DAYS, "{0} + to_days({1})");
    add(Ops.DateTimeOps.ADD_HOURS, "{0} + to_hours({1})");
    add(Ops.DateTimeOps.ADD_MINUTES, "{0} + to_minutes({1})");
    add(Ops.DateTimeOps.ADD_SECONDS, "{0} + to_seconds({1})");

    var yearsDiff = "date_part('year', age({1}, {0}))";
    var monthsDiff = "(" + yearsDiff + " * 12 + date_part('month', age({1}, {0})))";
    var weeksDiff = "trunc((cast({1} as date) - cast({0} as date))/7)";
    var daysDiff = "(cast({1} as date) - cast({0} as date))";
    var elapsedSeconds = "(epoch(cast({1} as timestamp)) - epoch(cast({0} as timestamp)))";
    var hoursDiff = "cast(trunc(" + elapsedSeconds + " / 3600) as bigint)";
    var minutesDiff = "cast(trunc(" + elapsedSeconds + " / 60) as bigint)";
    var secondsDiff = "cast(trunc" + elapsedSeconds + " as bigint)";

    add(Ops.DateTimeOps.DIFF_YEARS, yearsDiff);
    add(Ops.DateTimeOps.DIFF_MONTHS, monthsDiff);
    add(Ops.DateTimeOps.DIFF_WEEKS, weeksDiff);
    add(Ops.DateTimeOps.DIFF_DAYS, daysDiff);
    add(Ops.DateTimeOps.DIFF_HOURS, hoursDiff);
    add(Ops.DateTimeOps.DIFF_MINUTES, minutesDiff);
    add(Ops.DateTimeOps.DIFF_SECONDS, secondsDiff);

    addTypeNameToCode("boolean", Types.BIT, true);
    addTypeNameToCode("blob", Types.BINARY, true);
    addTypeNameToCode("blob", Types.VARBINARY, true);
    addTypeNameToCode("blob", Types.LONGVARBINARY, true);
    addTypeNameToCode("varchar", Types.LONGVARCHAR, true);
    addTypeNameToCode("varchar", Types.CLOB, true);
    addTypeNameToCode("timestamptz", Types.TIMESTAMP_WITH_TIMEZONE, true);
  }

  @Override
  public String serialize(String literal, int jdbcType) {
    if (jdbcType == Types.BOOLEAN || jdbcType == Types.BIT) {
      return "1".equals(literal) || "true".equals(literal) ? "true" : "false";
    } else {
      return super.serialize(literal, jdbcType);
    }
  }
}
