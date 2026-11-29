package com.querydsl.sql;

import static com.querydsl.sql.SQLExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.domain.QSurvey;
import java.sql.Types;
import org.junit.jupiter.api.Test;

public class DuckDBTemplatesTest extends AbstractSQLTemplatesTest {

  @Override
  protected SQLTemplates createTemplates() {
    return new DuckDBTemplates();
  }

  @Override
  @Test
  public void noFrom() {
    query.getMetadata().setProjection(Expressions.ONE);
    assertThat(query).hasToString("select 1");
  }

  @Override
  @SuppressWarnings("unchecked")
  @Test
  public void union() {
    var one = Expressions.ONE;
    var two = Expressions.TWO;
    var three = Expressions.THREE;
    Path<Integer> col1 = Expressions.path(Integer.class, "col1");
    Union union = query.union(select(one.as(col1)), select(two), select(three));
    assertThat(union.toString())
        .isEqualTo(
            """
            (select 1 as col1)
            union
            (select 2)
            union
            (select 3)""");
  }

  @Test
  @Override
  public void booleanTemplate() {
    assertSerialized(Expressions.booleanPath("b").eq(Expressions.TRUE), "b = true");
    assertSerialized(Expressions.booleanPath("b").eq(Expressions.FALSE), "b = false");
    query.setUseLiterals(true);
    query.where(Expressions.booleanPath("b").eq(true));
    assertThat(query.toString()).endsWith("where b = true");
  }

  @Test
  public void builder() {
    var templates = DuckDBTemplates.builder().quote().newLineToSingleSpace().build();

    assertThat(templates).isInstanceOf(DuckDBTemplates.class);
  }

  @Test
  public void forShare_notSupported() {
    assertThat(createTemplates().isForShareSupported()).isFalse();
  }

  @Test
  public void bit_isBoolean() {
    assertThat(createTemplates().getTypeNameForCode(Types.BIT)).isEqualTo("boolean");
  }

  @Test
  public void like_usesExplicitEscape() {
    var survey = QSurvey.survey;
    query.from(survey).where(survey.name.startsWith("a")).select(survey.id);
    assertThat(query.toString()).endsWith("where SURVEY.NAME like ? escape '\\'");
  }

  @Test
  public void precedence() {
    var p1 = getPrecedence(Ops.NEGATE);
    var p2 = getPrecedence(Ops.MULT, Ops.DIV, Ops.MOD);
    var p3 = getPrecedence(Ops.ADD, Ops.SUB);
    var p4 = getPrecedence(Ops.IS_NULL, Ops.IS_NOT_NULL);
    var p5 = getPrecedence(Ops.CONCAT);
    var p6 = getPrecedence(Ops.IN);
    var p7 = getPrecedence(Ops.BETWEEN);
    var p8 = getPrecedence(Ops.LIKE, Ops.LIKE_ESCAPE);
    var p9 = getPrecedence(Ops.LT, Ops.GT, Ops.LOE, Ops.GOE);
    var p10 = getPrecedence(Ops.EQ);
    var p11 = getPrecedence(Ops.NOT);
    var p12 = getPrecedence(Ops.AND);
    var p13 = getPrecedence(Ops.OR);

    assertThat(p1).isLessThan(p2);
    assertThat(p2).isLessThan(p3);
    assertThat(p3).isLessThan(p4);
    assertThat(p4).isLessThan(p5);
    assertThat(p5).isLessThan(p6);
    assertThat(p6).isLessThan(p7);
    assertThat(p7).isLessThan(p8);
    assertThat(p8).isLessThan(p9);
    assertThat(p9).isLessThan(p10);
    assertThat(p10).isLessThan(p11);
    assertThat(p11).isLessThan(p12);
    assertThat(p12).isLessThan(p13);
  }
}
