package com.querydsl.sql;

import static com.querydsl.sql.TableSampleMethod.BERNOULLI;
import static com.querydsl.sql.TableSampleMethod.SYSTEM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.sql.domain.QEmployee;
import com.querydsl.sql.domain.QSurvey;
import com.querydsl.sql.mssql.SQLServerQuery;
import com.querydsl.sql.mssql.SQLServerTableHints;
import org.junit.jupiter.api.Test;

class TableSampleTest {

  private static final QEmployee e = new QEmployee("e");

  private static final QSurvey s = new QSurvey("s");

  private static SQLQuery<?> query(SQLTemplates templates) {
    return new SQLQuery<Void>(new Configuration(templates));
  }

  @Test
  void postgresql() {
    assertThat(query(new PostgreSQLTemplates()).from(e).tableSample(SYSTEM, 10))
        .hasToString("from EMPLOYEE e tablesample system (10)");
    assertThat(query(new PostgreSQLTemplates()).from(e).tableSample(BERNOULLI, 2.5, 42))
        .hasToString("from EMPLOYEE e tablesample bernoulli (2.5) repeatable (42)");
  }

  @Test
  void db2() {
    assertThat(query(new DB2Templates()).from(e).tableSample(BERNOULLI, 50, 7))
        .hasToString("from EMPLOYEE e tablesample bernoulli (50) repeatable (7)");
  }

  @Test
  void sqlServer() {
    assertThat(query(new SQLServer2012Templates()).from(e).tableSample(SYSTEM, 10, 3))
        .hasToString("from EMPLOYEE e tablesample system (10 percent) repeatable (3)");
  }

  @Test
  void sqlServerSampleComesBeforeTableHints() {
    var query =
        new SQLServerQuery<Void>(null, new SQLServer2012Templates())
            .from(e)
            .tableSample(SYSTEM, 10)
            .tableHints(SQLServerTableHints.NOLOCK);

    assertThat(query).hasToString("from EMPLOYEE e tablesample system (10 percent) with (NOLOCK)");
  }

  @Test
  void sqlServerRejectsBernoulli() {
    var query = query(new SQLServer2012Templates()).from(e).tableSample(BERNOULLI, 10);

    assertThatThrownBy(query::toString)
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage("SQL Server supports only TABLESAMPLE SYSTEM");
  }

  @Test
  void oracleSampleGoesBeforeAlias() {
    assertThat(query(new OracleTemplates()).from(e).tableSample(BERNOULLI, 10))
        .hasToString("from EMPLOYEE sample (10) e");
    assertThat(query(new OracleTemplates()).from(e).tableSample(SYSTEM, 0.5, 9))
        .hasToString("from EMPLOYEE sample block (0.5) seed (9) e");
  }

  @Test
  void oracleOmitsFullSample() {
    assertThat(query(new OracleTemplates()).from(e).tableSample(BERNOULLI, 100))
        .hasToString("from EMPLOYEE e");
  }

  @Test
  void sampleOfJoinedTable() {
    var query =
        query(new PostgreSQLTemplates())
            .from(e)
            .innerJoin(s)
            .tableSample(BERNOULLI, 20)
            .on(s.id.eq(e.id));

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            inner join SURVEY s tablesample bernoulli (20)
            on s.ID = e.ID\
            """);
  }

  @Test
  void unsupportedDialectsFail() {
    for (SQLTemplates templates :
        new SQLTemplates[] {
          new H2Templates(), new HSQLDBTemplates(), new MySQLTemplates(), new SQLiteTemplates()
        }) {
      var query = query(templates).from(e).tableSample(SYSTEM, 10);

      assertThatThrownBy(query::toString)
          .isInstanceOf(UnsupportedOperationException.class)
          .hasMessage(templates.getClass().getSimpleName() + " does not support TABLESAMPLE");
    }
  }

  @Test
  void percentMustBeBetweenZeroAndHundred() {
    var query = query(new PostgreSQLTemplates()).from(e);

    assertThatThrownBy(() -> query.tableSample(SYSTEM, 101))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Sample percentage must be between 0 and 100: 101");
  }

  @Test
  void sampleRequiresTable() {
    var query = query(new PostgreSQLTemplates());

    assertThatThrownBy(() -> query.tableSample(SYSTEM, 10))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("tableSample() must follow a table in from() or a join");
  }
}
