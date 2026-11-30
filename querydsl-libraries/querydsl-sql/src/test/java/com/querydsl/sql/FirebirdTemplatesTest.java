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

import static com.querydsl.sql.SQLExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.dml.SQLDeleteClause;
import com.querydsl.sql.dml.SQLInsertClause;
import com.querydsl.sql.dml.SQLUpdateClause;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

public class FirebirdTemplatesTest extends AbstractSQLTemplatesTest {

  @Override
  protected SQLTemplates createTemplates() {
    return new FirebirdTemplates();
  }

  @Override
  @Test
  public void arithmetic() {
    // uses additional casts
  }

  @SuppressWarnings("unchecked")
  @Test
  @Override
  public void union() {
    var one = Expressions.ONE;
    var two = Expressions.TWO;
    var three = Expressions.THREE;
    Path<Integer> col1 = Expressions.numberPath(Integer.class, "col1");
    Union union = query.union(select(one.as(col1)), select(two), select(three));

    assertThat(union.toString())
        .isEqualTo(
            """
            select 1 as col1 from RDB$DATABASE
            union
            select 2 from RDB$DATABASE
            union
            select 3 from RDB$DATABASE\
            """);
  }

  @Test
  public void dmlParametersAreNotCast() {
    var templates = new FirebirdTemplates();
    var total = Expressions.numberPath(BigDecimal.class, survey1, "TOTAL");
    var amount = new BigDecimal("12.50");

    assertThat(
            new SQLInsertClause(null, templates, survey1).set(survey1.name, "a").set(total, amount))
        .hasToString("insert into SURVEY (NAME, TOTAL)\nvalues (?, ?)");
    assertThat(
            new SQLUpdateClause(null, templates, survey1)
                .set(total, amount)
                .where(total.eq(amount)))
        .hasToString("update SURVEY\nset TOTAL = ?\nwhere SURVEY.TOTAL = ?");
    assertThat(new SQLDeleteClause(null, templates, survey1).where(total.eq(amount)))
        .hasToString("delete from SURVEY\nwhere SURVEY.TOTAL = ?");
  }

  @Test
  public void selectParametersAreCast() {
    assertThat(query.select(Expressions.constant(new BigDecimal("12.50"))).from(survey1))
        .hasToString("select cast(? as numeric) from SURVEY survey1");
    assertThat(
            new SQLInsertClause(null, new FirebirdTemplates(), survey1)
                .columns(survey1.name)
                .select(select(Expressions.constant("a")).from(survey2)))
        .hasToString(
            "insert into SURVEY (NAME)\nselect cast(? as varchar(256))\nfrom SURVEY survey2");
  }

  @Test
  public void precedence() {
    // concat
    // *, /, +, -
    // comparison
    // NOT
    // AND
    // OR

    var p1 = getPrecedence(Ops.CONCAT);
    var p2 = getPrecedence(Ops.NEGATE);
    var p3 = getPrecedence(Ops.MULT, Ops.DIV);
    var p4 = getPrecedence(Ops.SUB, Ops.ADD);
    var p5 =
        getPrecedence(
            Ops.EQ,
            Ops.GOE,
            Ops.GT,
            Ops.LT,
            Ops.NE,
            Ops.IS_NULL,
            Ops.IS_NOT_NULL,
            Ops.MATCHES,
            Ops.IN,
            Ops.LIKE,
            Ops.LIKE_ESCAPE,
            Ops.BETWEEN);
    var p6 = getPrecedence(Ops.NOT);
    var p7 = getPrecedence(Ops.AND);
    var p8 = getPrecedence(Ops.XOR, Ops.XNOR);
    var p9 = getPrecedence(Ops.OR);

    assertThat(p1 < p2).isTrue();
    assertThat(p2 < p3).isTrue();
    assertThat(p3 < p4).isTrue();
    assertThat(p4 < p5).isTrue();
    assertThat(p5 < p6).isTrue();
    assertThat(p6 < p7).isTrue();
    assertThat(p7 < p8).isTrue();
    assertThat(p8 < p9).isTrue();
  }
}
