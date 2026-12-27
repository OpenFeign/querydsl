package com.querydsl.sql;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.dsl.DatePath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.MathExpressions;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

public class CockroachDBTemplatesTest extends PostgreSQLTemplatesTest {

  @Override
  protected SQLTemplates createTemplates() {
    return new CockroachDBTemplates();
  }

  @Test
  public void quotesCockroachDBKeywords() {
    assertThat(createTemplates().quoteIdentifier("family")).isEqualTo("\"family\"");
    assertThat(createTemplates().quoteIdentifier("index")).isEqualTo("index");
  }

  @Test
  public void sqrtCastsToFloat() {
    assertSerialized(Expressions.numberPath(Integer.class, "i").sqrt(), "sqrt(cast(i as float8))");
  }

  @Test
  public void powerCastsToFloat() {
    assertSerialized(
        MathExpressions.power(Expressions.numberPath(Integer.class, "i"), 2),
        "power(cast(i as float8),cast(? as float8))");
  }

  private static final String COMPLETED_MONTHS_SQL =
      """
      cast((((extract(year from cast(b as timestamptz)) - extract(year from cast(a as \
      timestamptz))) * 12 + extract(month from cast(b as timestamptz)) - extract(month from \
      cast(a as timestamptz))) - case when ((extract(year from cast(b as timestamptz)) - \
      extract(year from cast(a as timestamptz))) * 12 + extract(month from cast(b as \
      timestamptz)) - extract(month from cast(a as timestamptz))) > 0 and (extract(day from \
      cast(b as timestamptz)) * 86400 + extract(hour from cast(b as timestamptz)) * 3600 + \
      extract(minute from cast(b as timestamptz)) * 60 + extract(second from cast(b as \
      timestamptz))) < (extract(day from cast(a as timestamptz)) * 86400 + extract(hour from \
      cast(a as timestamptz)) * 3600 + extract(minute from cast(a as timestamptz)) * 60 + \
      extract(second from cast(a as timestamptz))) then 1 when ((extract(year from cast(b as \
      timestamptz)) - extract(year from cast(a as timestamptz))) * 12 + extract(month from \
      cast(b as timestamptz)) - extract(month from cast(a as timestamptz))) < 0 and \
      (extract(day from cast(b as timestamptz)) * 86400 + extract(hour from cast(b as \
      timestamptz)) * 3600 + extract(minute from cast(b as timestamptz)) * 60 + extract(second \
      from cast(b as timestamptz))) > (extract(day from cast(a as timestamptz)) * 86400 + \
      extract(hour from cast(a as timestamptz)) * 3600 + extract(minute from cast(a as \
      timestamptz)) * 60 + extract(second from cast(a as timestamptz))) then -1 else 0 end) as \
      int8)\
      """;

  @Test
  public void monthDiffCountsCompletedCalendarMonths() {
    assertSerialized(
        SQLExpressions.datediff(DatePart.month, datePath("a"), datePath("b")),
        COMPLETED_MONTHS_SQL);
  }

  @Test
  public void yearDiffDividesCompletedMonths() {
    var completedMonths = COMPLETED_MONTHS_SQL.substring(5, COMPLETED_MONTHS_SQL.length() - 9);
    assertSerialized(
        SQLExpressions.datediff(DatePart.year, datePath("a"), datePath("b")),
        "cast(trunc(" + completedMonths + " / 12) as int8)");
  }

  @Override
  @Test
  public void datediff_uses_elapsed_time() {
    var elapsed = "extract(epoch from (cast(b as timestamptz) - cast(a as timestamptz)))";
    assertSerialized(
        SQLExpressions.datediff(DatePart.second, datePath("a"), datePath("b")),
        "cast(trunc(" + elapsed + ") as int8)");
    assertSerialized(
        SQLExpressions.datediff(DatePart.minute, datePath("a"), datePath("b")),
        "cast(trunc(" + elapsed + " / 60) as int8)");
    assertSerialized(
        SQLExpressions.datediff(DatePart.hour, datePath("a"), datePath("b")),
        "cast(trunc(" + elapsed + " / 3600) as int8)");
  }

  private static DatePath<LocalDate> datePath(String name) {
    return Expressions.datePath(LocalDate.class, name);
  }

  @Test
  public void builderBuildsCockroachDBTemplates() {
    assertThat(CockroachDBTemplates.builder().quote().build())
        .isExactlyInstanceOf(CockroachDBTemplates.class);
  }
}
