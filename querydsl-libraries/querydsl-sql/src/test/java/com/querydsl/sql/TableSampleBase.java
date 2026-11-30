package com.querydsl.sql;

import static com.querydsl.core.Target.SQLSERVER;
import static com.querydsl.sql.Constants.employee;
import static com.querydsl.sql.Constants.employee2;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.testutil.ExcludeIn;
import org.junit.jupiter.api.Test;

public abstract class TableSampleBase extends AbstractBaseTest {

  private TableSampleMethod rowSampling() {
    return target == SQLSERVER ? TableSampleMethod.SYSTEM : TableSampleMethod.BERNOULLI;
  }

  @Test
  public void fullSampleReturnsAllRows() {
    var all = query().from(employee).select(employee.id).orderBy(employee.id.asc()).fetch();

    var sampled =
        query()
            .from(employee)
            .tableSample(rowSampling(), 100)
            .select(employee.id)
            .orderBy(employee.id.asc())
            .fetch();

    assertThat(sampled).isNotEmpty().isEqualTo(all);
  }

  @Test
  public void systemSampleOfWholeTable() {
    var count = query().from(employee).fetchCount();

    assertThat(query().from(employee).tableSample(TableSampleMethod.SYSTEM, 100).fetchCount())
        .isEqualTo(count);
  }

  @Test
  public void repeatableSampleIsStable() {
    var first =
        query()
            .from(employee)
            .tableSample(rowSampling(), 50, 42)
            .select(employee.id)
            .orderBy(employee.id.asc())
            .fetch();
    var second =
        query()
            .from(employee)
            .tableSample(rowSampling(), 50, 42)
            .select(employee.id)
            .orderBy(employee.id.asc())
            .fetch();

    assertThat(second).isEqualTo(first);
  }

  @Test
  @ExcludeIn(SQLSERVER)
  public void sampleOfJoinedTable() {
    var joined =
        query()
            .from(employee)
            .innerJoin(employee2)
            .tableSample(TableSampleMethod.BERNOULLI, 100)
            .on(employee2.superiorId.eq(employee.id))
            .fetchCount();

    assertThat(joined)
        .isEqualTo(
            query()
                .from(employee)
                .innerJoin(employee2)
                .on(employee2.superiorId.eq(employee.id))
                .fetchCount());
  }
}
