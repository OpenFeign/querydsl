package com.querydsl.sql.cockroachdb;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.domain.QEmployee;
import com.querydsl.sql.domain.QSurvey;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CockroachDBQueryTest {

  private CockroachDBQuery<?> query;

  private final QSurvey survey = new QSurvey("survey");

  private final QEmployee employee = new QEmployee("employee");

  @BeforeEach
  void setUp() {
    query =
        new CockroachDBQuery<Void>(
            null, CockroachDBTemplates.builder().newLineToSingleSpace().build());
  }

  @Test
  void asOfSystemTimeInterval() {
    query.from(survey).asOfSystemTime("-10s").where(survey.id.eq(1)).select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo(
            "select survey.NAME from SURVEY survey as of system time '-10s' where survey.ID = ?");
  }

  @Test
  void asOfSystemTimeEscapesQuotes() {
    query.from(survey).asOfSystemTime("x' or '1").select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo("select survey.NAME from SURVEY survey as of system time 'x'' or ''1'");
  }

  @Test
  void asOfSystemTimeInstant() {
    query
        .from(survey)
        .asOfSystemTime(Instant.parse("2026-01-02T03:04:05.123456Z"))
        .select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo(
            "select survey.NAME from SURVEY survey as of system time '2026-01-02T03:04:05.123456Z'");
  }

  @Test
  void asOfSystemTimeAfterJoins() {
    query
        .from(survey)
        .innerJoin(employee)
        .on(employee.id.eq(survey.id))
        .asOfFollowerReadTimestamp()
        .select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo(
            """
            select survey.NAME from SURVEY survey inner join EMPLOYEE employee\
             on employee.ID = survey.ID as of system time follower_read_timestamp()\
            """);
  }

  @Test
  void asOfSystemTimeTwiceKeepsLastValue() {
    query.from(survey).asOfSystemTime("-10s").asOfSystemTime("-5s").select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo("select survey.NAME from SURVEY survey as of system time '-5s'");
  }

  @Test
  void asOfFollowerReadTimestampReplacesEarlierAsOfSystemTime() {
    query.from(survey).asOfSystemTime("-10s").asOfFollowerReadTimestamp().select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo(
            "select survey.NAME from SURVEY survey as of system time follower_read_timestamp()");
  }

  @Test
  void asOfSystemTimeKeepsPlaceholderSyntaxLiteral() {
    query.from(survey).asOfSystemTime("{0}").select(survey.name);
    assertThat(renderSingleLineSql())
        .isEqualTo("select survey.NAME from SURVEY survey as of system time '{0}'");
  }

  @Test
  void cloneKeepsSingleAsOfClause() {
    query.from(survey).asOfSystemTime("-10s").select(survey.name);
    var clonedQuery = query.clone(null).asOfSystemTime("-5s");
    assertThat(clonedQuery.toString().replace('\n', ' '))
        .isEqualTo("select survey.NAME from SURVEY survey as of system time '-5s'");
  }

  @Test
  void forShareNoWaitOf() {
    query.from(survey).forShare().of(survey).noWait();
    assertThat(renderSingleLineSql()).isEqualTo("from SURVEY survey for share of SURVEY nowait");
  }

  @Test
  void distinctOn() {
    query.from(employee).distinctOn(employee.datefield).select(employee.id);
    assertThat(renderSingleLineSql())
        .isEqualTo("select distinct on(employee.DATEFIELD) employee.ID from EMPLOYEE employee");
  }

  private String renderSingleLineSql() {
    return query.toString().replace('\n', ' ');
  }
}
