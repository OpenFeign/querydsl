package com.querydsl.sql;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.MathExpressions;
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

  @Test
  public void builder() {
    assertThat(CockroachDBTemplates.builder().quote().build())
        .isInstanceOf(CockroachDBTemplates.class);
  }
}
