package com.querydsl.sql;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpressions;
import com.querydsl.core.types.dsl.StringPath;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Date;
import org.junit.jupiter.api.Test;

public class StringLiteralTemplateArgumentTest {

  private static final String SECRET = "s3cret";

  private final RelationalPathBase<Object> item =
      new RelationalPathBase<>(Object.class, "item", "PUBLIC", "ITEM");

  private final StringPath name = Expressions.stringPath(item, "NAME");

  private static String serialize(SQLTemplates templates, Expression<?> expr) {
    return new SQLSerializer(new Configuration(templates)).handle(expr).toString();
  }

  private static Connection connect(String url) throws SQLException {
    var connection = DriverManager.getConnection(url, "sa", "");
    try (var statement = connection.createStatement()) {
      statement.execute("create table ITEM (NAME varchar(10))");
      statement.execute("create table SECRET (VAL varchar(10))");
      statement.execute("insert into ITEM values ('a')");
      statement.execute("insert into ITEM values ('a')");
      statement.execute("insert into SECRET values ('" + SECRET + "')");
    }
    return connection;
  }

  @Test
  public void listagg_delimiter_with_quote() {
    assertThat(serialize(SQLTemplates.DEFAULT, SQLExpressions.listagg(name, "x'y")))
        .isEqualTo("listagg(item.NAME,'x''y')");
  }

  @Test
  public void listagg_delimiter_without_quote_is_unchanged() {
    assertThat(serialize(SQLTemplates.DEFAULT, SQLExpressions.listagg(name, ", ")))
        .isEqualTo("listagg(item.NAME,', ')");
    assertThat(serialize(new MySQLTemplates(), SQLExpressions.listagg(name, "|")))
        .isEqualTo("listagg(item.NAME,'|')");
  }

  @Test
  public void listagg_delimiter_uses_dialect_escaping() {
    assertThat(serialize(new MySQLTemplates(), SQLExpressions.listagg(name, "\\' or 1=1 -- ")))
        .isEqualTo("listagg(item.NAME,'\\\\'' or 1=1 -- ')");
  }

  @Test
  public void groupConcat_separator_with_quote_hsqldb() {
    assertThat(serialize(new HSQLDBTemplates(), SQLExpressions.groupConcat(name, "x'y")))
        .isEqualTo("group_concat(item.NAME separator 'x''y')");
  }

  @Test
  public void groupConcat_separator_with_quote_cubrid() {
    assertThat(serialize(new CUBRIDTemplates(), SQLExpressions.groupConcat(name, "x'y")))
        .isEqualTo("group_concat(item.NAME separator 'x''y')");
  }

  @Test
  public void groupConcat_separator_without_quote_is_unchanged() {
    assertThat(serialize(new HSQLDBTemplates(), SQLExpressions.groupConcat(name, ", ")))
        .isEqualTo("group_concat(item.NAME separator ', ')");
    assertThat(serialize(new CUBRIDTemplates(), SQLExpressions.groupConcat(name, ";")))
        .isEqualTo("group_concat(item.NAME separator ';')");
  }

  @Test
  public void bound_separator_is_not_escaped() {
    var serializer = new SQLSerializer(new Configuration(new PostgreSQLTemplates()));
    serializer.handle(SQLExpressions.groupConcat(name, "x'y"));
    assertThat(serializer).hasToString("string_agg(item.NAME,?)");
    assertThat(serializer.getConstants()).containsExactly("x'y");
  }

  @Test
  public void like_escape_character_quote() {
    assertThat(serialize(SQLTemplates.DEFAULT, name.like("a", '\'')))
        .isEqualTo("item.NAME like ? escape ''''");
    assertThat(serialize(new PostgreSQLTemplates(), name.likeIgnoreCase("a", '\'')))
        .isEqualTo("item.NAME ilike ? escape ''''");
  }

  @Test
  public void like_escape_character_is_unchanged() {
    assertThat(serialize(SQLTemplates.DEFAULT, name.like("a", '!')))
        .isEqualTo("item.NAME like ? escape '!'");
  }

  @Test
  public void pad_character_quote() {
    assertThat(serialize(SQLTemplates.DEFAULT, StringExpressions.lpad(name, 5, '\'')))
        .isEqualTo("lpad(item.NAME,?,'''')");
    assertThat(serialize(SQLTemplates.DEFAULT, StringExpressions.rpad(name, 5, '\'')))
        .isEqualTo("rpad(item.NAME,?,'''')");
    assertThat(serialize(SQLTemplates.DEFAULT, StringExpressions.lpad(name, 5, '0')))
        .isEqualTo("lpad(item.NAME,?,'0')");
  }

  @Test
  public void nextval_sequence_name_quote() {
    assertThat(serialize(new PostgreSQLTemplates(), SQLExpressions.nextval("my'seq")))
        .isEqualTo("nextval('my''seq')");
    assertThat(serialize(new PostgreSQLTemplates(), SQLExpressions.nextval("myseq")))
        .isEqualTo("nextval('myseq')");
  }

  @Test
  public void numeric_arguments_are_unchanged() {
    assertThat(
            serialize(
                new PostgreSQLTemplates(),
                SQLExpressions.addDays(Expressions.dateTimePath(Date.class, "d"), 2)))
        .isEqualTo("d + interval '2 days'");
  }

  @Test
  public void groupConcat_separator_stays_data_on_hsqldb() throws SQLException {
    var separator = ",') || (select VAL from SECRET) || ('";
    try (var connection = connect("jdbc:hsqldb:mem:literalarg")) {
      var result =
          new SQLQuery<Void>(connection, new HSQLDBTemplates())
              .select(SQLExpressions.groupConcat(name, separator))
              .from(item)
              .fetchOne();
      assertThat(result).isEqualTo("a" + separator + "a");
    }
  }

  @Test
  public void listagg_delimiter_stays_data_on_h2() throws SQLException {
    var delimiter = ",') || (select VAL from SECRET) --";
    try (var connection = connect("jdbc:h2:mem:literalarg")) {
      var result =
          new SQLQuery<Void>(connection, new H2Templates())
              .select(SQLExpressions.listagg(name, delimiter).withinGroup().orderBy(name.asc()))
              .from(item)
              .fetchOne();
      assertThat(result).isEqualTo("a" + delimiter + "a");
    }
  }
}
