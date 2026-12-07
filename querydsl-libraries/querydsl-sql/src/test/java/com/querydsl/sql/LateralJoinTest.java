package com.querydsl.sql;

import static com.querydsl.sql.SQLExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.sql.domain.QArrayRows;
import com.querydsl.sql.domain.QEmployee;
import org.junit.jupiter.api.Test;

class LateralJoinTest {

  private static final QEmployee e = new QEmployee("e");

  private static final QEmployee sub = new QEmployee("sub");

  private static final PathBuilder<Object> x = new PathBuilder<>(Object.class, "x");

  private static final NumberPath<Integer> tag = Expressions.numberPath(Integer.class, "tag");

  private static SQLQuery<?> query(SQLTemplates templates) {
    return new SQLQuery<Void>(new Configuration(templates));
  }

  private static SQLQuery<Integer> subordinates() {
    return select(sub.id).from(sub).where(sub.superiorId.eq(e.id));
  }

  @Test
  void crossJoinLateral() {
    var query = query(new PostgreSQLTemplates()).from(e).crossJoin(subordinates(), x).lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e, lateral (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) as x\
            """);
  }

  @Test
  void leftJoinLateralWithoutConditionJoinsOnTrue() {
    var query = query(new PostgreSQLTemplates()).from(e).leftJoin(subordinates(), x).lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            left join lateral (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) as x
            on 1 = 1\
            """);
  }

  @Test
  void innerJoinLateralWithCondition() {
    var query =
        query(new MySQLTemplates())
            .from(e)
            .innerJoin(subordinates(), x)
            .on(x.getNumber("ID", Integer.class).gt(1))
            .lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            inner join lateral (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) as x
            on x.ID > ?\
            """);
  }

  @Test
  void oracleLateral() {
    var query = query(new OracleTemplates()).from(e).join(subordinates(), x).lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            join lateral (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) x
            on 1 = 1\
            """);
  }

  @Test
  void db2AndHsqldbLateral() {
    var expected =
        """
        from EMPLOYEE e, lateral (select sub.ID
        from EMPLOYEE sub
        where sub.SUPERIOR_ID = e.ID) as x\
        """;

    assertThat(query(new DB2Templates()).from(e).crossJoin(subordinates(), x).lateral())
        .hasToString(expected);
    assertThat(query(new HSQLDBTemplates()).from(e).crossJoin(subordinates(), x).lateral())
        .hasToString(expected);
  }

  @Test
  void sqlServerCrossApply() {
    var query = query(new SQLServer2012Templates()).from(e).crossJoin(subordinates(), x).lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            cross apply (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) as x\
            """);
  }

  @Test
  void sqlServerOuterApply() {
    var query = query(new SQLServer2012Templates()).from(e).leftJoin(subordinates(), x).lateral();

    assertThat(query)
        .hasToString(
            """
            from EMPLOYEE e
            outer apply (select sub.ID
            from EMPLOYEE sub
            where sub.SUPERIOR_ID = e.ID) as x\
            """);
  }

  @Test
  void sqlServerApplyRejectsCondition() {
    var query =
        query(new SQLServer2012Templates())
            .from(e)
            .leftJoin(subordinates(), x)
            .on(Expressions.TRUE.isTrue())
            .lateral();

    assertThatThrownBy(query::toString)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("APPLY takes no join condition");
  }

  @Test
  void lateralUnnest() {
    var a = QArrayRows.arrayRows;
    var query =
        query(new PostgreSQLTemplates())
            .select(a.id, tag)
            .from(a)
            .crossJoin(SQLArrayExpressions.unnest(a.tags, tag))
            .lateral();

    assertThat(query)
        .hasToString(
            """
            select a.ID, tag
            from ARRAY_ROWS a, lateral unnest(a.TAGS) as tag(tag)\
            """);
  }

  @Test
  void rightJoinLateralIsRejected() {
    var query = query(new PostgreSQLTemplates()).from(e).rightJoin(subordinates(), x).lateral();

    assertThatThrownBy(query::toString)
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("inner, left and cross joins");
  }

  @Test
  void unsupportedDialectsFail() {
    for (SQLTemplates templates :
        new SQLTemplates[] {
          new H2Templates(), new MariaDBTemplates(), new DerbyTemplates(), new SQLiteTemplates()
        }) {
      var query = query(templates).from(e).crossJoin(subordinates(), x).lateral();

      assertThatThrownBy(query::toString)
          .isInstanceOf(UnsupportedOperationException.class)
          .hasMessage(templates.getClass().getSimpleName() + " does not support LATERAL joins");
    }
  }

  @Test
  void lateralRequiresJoin() {
    var query = query(new PostgreSQLTemplates()).from(e);

    assertThatThrownBy(query::lateral)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("lateral() must follow a join");
  }

  @Test
  void crossJoinWithoutLateral() {
    var query = query(new PostgreSQLTemplates()).from(e).crossJoin(sub);

    assertThat(query).hasToString("from EMPLOYEE e, EMPLOYEE sub");
  }
}
