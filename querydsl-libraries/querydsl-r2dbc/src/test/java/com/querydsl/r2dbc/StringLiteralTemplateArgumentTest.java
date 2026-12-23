package com.querydsl.r2dbc;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpressions;
import com.querydsl.core.types.dsl.StringPath;
import org.junit.jupiter.api.Test;

public class StringLiteralTemplateArgumentTest {

  private final StringPath name = Expressions.stringPath("name");

  private static String serialize(SQLTemplates templates, Expression<?> expr) {
    return new SQLSerializer(new Configuration(templates)).handle(expr).toString();
  }

  @Test
  public void listagg_delimiter_with_quote() {
    assertThat(serialize(SQLTemplates.DEFAULT, R2DBCExpressions.listagg(name, "x'y")))
        .isEqualTo("listagg(name,'x''y')");
    assertThat(serialize(new H2Templates(), R2DBCExpressions.listagg(name, "x'y")))
        .isEqualTo("listagg(name,'x''y')");
  }

  @Test
  public void listagg_delimiter_without_quote_is_unchanged() {
    assertThat(serialize(SQLTemplates.DEFAULT, R2DBCExpressions.listagg(name, ", ")))
        .isEqualTo("listagg(name,', ')");
  }

  @Test
  public void listagg_delimiter_uses_dialect_escaping() {
    assertThat(serialize(new MySQLTemplates(), R2DBCExpressions.listagg(name, "\\' or 1=1 -- ")))
        .isEqualTo("listagg(name,'\\\\'' or 1=1 -- ')");
  }

  @Test
  public void bound_separator_is_not_escaped() {
    var serializer = new SQLSerializer(new Configuration(new PostgreSQLTemplates()));
    serializer.handle(R2DBCExpressions.groupConcat(name, "x'y"));
    assertThat(serializer).hasToString("string_agg(name,?)");
    assertThat(serializer.getConstants()).containsExactly("x'y");
  }

  @Test
  public void like_escape_character_quote() {
    assertThat(serialize(new H2Templates(), name.like("a", '\'')))
        .isEqualTo("name like ? escape ''''");
    assertThat(serialize(new H2Templates(), name.like("a", '!')))
        .isEqualTo("name like ? escape '!'");
  }

  @Test
  public void pad_character_quote() {
    assertThat(serialize(new H2Templates(), StringExpressions.lpad(name, 5, '\'')))
        .isEqualTo("lpad(name,?,'''')");
    assertThat(serialize(new H2Templates(), StringExpressions.lpad(name, 5, '0')))
        .isEqualTo("lpad(name,?,'0')");
  }

  @Test
  public void nextval_sequence_name_quote() {
    assertThat(serialize(new PostgreSQLTemplates(), R2DBCExpressions.nextval("my'seq")))
        .isEqualTo("nextval('my''seq')");
  }
}
