package com.querydsl.sql;

import static com.querydsl.core.Target.SQLSERVER;
import static com.querydsl.sql.Constants.employee;
import static com.querydsl.sql.Constants.employee2;
import static com.querydsl.sql.SQLExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.Tuple;
import com.querydsl.core.testutil.ExcludeIn;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.domain.QEmployee;
import java.util.List;
import org.junit.jupiter.api.Test;

public abstract class LateralJoinBase extends AbstractBaseTest {

  private final QEmployee sub = new QEmployee("sub");

  private final Path<Object> x = Expressions.path(Object.class, "x");

  private final NumberPath<Integer> subId = Expressions.numberPath(Integer.class, x, "sub_id");

  private SQLQuery<Integer> subordinates() {
    return select(sub.id.as("sub_id")).from(sub).where(sub.superiorId.eq(employee.id));
  }

  private static List<String> pairs(List<Tuple> rows, Path<Integer> left, Path<Integer> right) {
    return rows.stream().map(row -> row.get(left) + ":" + row.get(right)).toList();
  }

  @Test
  public void crossJoinLateral() {
    var lateral =
        query()
            .select(employee.id, subId)
            .from(employee)
            .crossJoin(subordinates(), x)
            .lateral()
            .orderBy(employee.id.asc(), subId.asc())
            .fetch();
    var joined =
        query()
            .select(employee.id, employee2.id)
            .from(employee)
            .innerJoin(employee2)
            .on(employee2.superiorId.eq(employee.id))
            .orderBy(employee.id.asc(), employee2.id.asc())
            .fetch();

    assertThat(pairs(lateral, employee.id, subId))
        .isNotEmpty()
        .isEqualTo(pairs(joined, employee.id, employee2.id));
  }

  @Test
  public void leftJoinLateralKeepsRowsWithoutMatches() {
    var lateral =
        query()
            .select(employee.id, subId)
            .from(employee)
            .leftJoin(subordinates(), x)
            .lateral()
            .orderBy(employee.id.asc(), subId.asc())
            .fetch();
    var joined =
        query()
            .select(employee.id, employee2.id)
            .from(employee)
            .leftJoin(employee2)
            .on(employee2.superiorId.eq(employee.id))
            .orderBy(employee.id.asc(), employee2.id.asc())
            .fetch();

    var lateralPairs = pairs(lateral, employee.id, subId);
    assertThat(lateralPairs.stream().filter(pair -> pair.endsWith(":null"))).isNotEmpty();
    assertThat(lateralPairs).isEqualTo(pairs(joined, employee.id, employee2.id));
  }

  @Test
  @ExcludeIn(SQLSERVER)
  public void innerJoinLateralWithCondition() {
    var maxId = query().select(employee.id.max()).from(employee).fetchOne();

    var lateral =
        query()
            .select(employee.id, subId)
            .from(employee)
            .innerJoin(subordinates(), x)
            .on(subId.lt(maxId))
            .lateral()
            .orderBy(employee.id.asc(), subId.asc())
            .fetch();
    var joined =
        query()
            .select(employee.id, employee2.id)
            .from(employee)
            .innerJoin(employee2)
            .on(employee2.superiorId.eq(employee.id), employee2.id.lt(maxId))
            .orderBy(employee.id.asc(), employee2.id.asc())
            .fetch();

    assertThat(pairs(lateral, employee.id, subId))
        .isEqualTo(pairs(joined, employee.id, employee2.id));
  }
}
