package com.querydsl.sql;

import static org.junit.Assert.assertEquals;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpressions;
import com.querydsl.core.types.dsl.StringPath;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Collections;
import java.util.Date;
import org.junit.Test;

public class StringLiteralTemplateArgumentTest {

  private static final String SECRET = "s3cret";

  private final RelationalPathBase<Object> item =
      new RelationalPathBase<>(Object.class, "item", "PUBLIC", "ITEM");

  private final StringPath name = Expressions.stringPath(item, "NAME");

  private static String serialize(SQLTemplates templates, Expression<?> expr) {
    return new SQLSerializer(new Configuration(templates)).handle(expr).toString();
  }

  private static Connection connect(String url) throws SQLException {
    Connection connection = DriverManager.getConnection(url, "sa", "");
    try (Statement statement = connection.createStatement()) {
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
    assertEquals(
        "listagg(item.NAME,'x''y')",
        serialize(SQLTemplates.DEFAULT, SQLExpressions.listagg(name, "x'y")));
  }

  @Test
  public void listagg_delimiter_without_quote_is_unchanged() {
    assertEquals(
        "listagg(item.NAME,', ')",
        serialize(SQLTemplates.DEFAULT, SQLExpressions.listagg(name, ", ")));
    assertEquals(
        "listagg(item.NAME,'|')",
        serialize(new MySQLTemplates(), SQLExpressions.listagg(name, "|")));
  }

  @Test
  public void listagg_delimiter_uses_dialect_escaping() {
    assertEquals(
        "listagg(item.NAME,'\\\\'' or 1=1 -- ')",
        serialize(new MySQLTemplates(), SQLExpressions.listagg(name, "\\' or 1=1 -- ")));
  }

  @Test
  public void groupConcat_separator_with_quote_hsqldb() {
    assertEquals(
        "group_concat(item.NAME separator 'x''y')",
        serialize(new HSQLDBTemplates(), SQLExpressions.groupConcat(name, "x'y")));
  }

  @Test
  public void groupConcat_separator_with_quote_cubrid() {
    assertEquals(
        "group_concat(item.NAME separator 'x''y')",
        serialize(new CUBRIDTemplates(), SQLExpressions.groupConcat(name, "x'y")));
  }

  @Test
  public void groupConcat_separator_without_quote_is_unchanged() {
    assertEquals(
        "group_concat(item.NAME separator ', ')",
        serialize(new HSQLDBTemplates(), SQLExpressions.groupConcat(name, ", ")));
    assertEquals(
        "group_concat(item.NAME separator ';')",
        serialize(new CUBRIDTemplates(), SQLExpressions.groupConcat(name, ";")));
  }

  @Test
  public void bound_separator_is_not_escaped() {
    SQLSerializer serializer = new SQLSerializer(new Configuration(new PostgreSQLTemplates()));
    serializer.handle(SQLExpressions.groupConcat(name, "x'y"));
    assertEquals("string_agg(item.NAME,?)", serializer.toString());
    assertEquals(Collections.<Object>singletonList("x'y"), serializer.getConstants());
  }

  @Test
  public void like_escape_character_quote() {
    assertEquals(
        "item.NAME like ? escape ''''", serialize(SQLTemplates.DEFAULT, name.like("a", '\'')));
    assertEquals(
        "item.NAME ilike ? escape ''''",
        serialize(new PostgreSQLTemplates(), name.likeIgnoreCase("a", '\'')));
  }

  @Test
  public void like_escape_character_is_unchanged() {
    assertEquals(
        "item.NAME like ? escape '!'", serialize(SQLTemplates.DEFAULT, name.like("a", '!')));
  }

  @Test
  public void pad_character_quote() {
    assertEquals(
        "lpad(item.NAME,?,'''')",
        serialize(SQLTemplates.DEFAULT, StringExpressions.lpad(name, 5, '\'')));
    assertEquals(
        "rpad(item.NAME,?,'''')",
        serialize(SQLTemplates.DEFAULT, StringExpressions.rpad(name, 5, '\'')));
    assertEquals(
        "lpad(item.NAME,?,'0')",
        serialize(SQLTemplates.DEFAULT, StringExpressions.lpad(name, 5, '0')));
  }

  @Test
  public void nextval_sequence_name_quote() {
    assertEquals(
        "nextval('my''seq')",
        serialize(new PostgreSQLTemplates(), SQLExpressions.nextval("my'seq")));
    assertEquals(
        "nextval('myseq')", serialize(new PostgreSQLTemplates(), SQLExpressions.nextval("myseq")));
  }

  @Test
  public void numeric_arguments_are_unchanged() {
    assertEquals(
        "d + interval '2 days'",
        serialize(
            new PostgreSQLTemplates(),
            SQLExpressions.addDays(Expressions.dateTimePath(Date.class, "d"), 2)));
  }

  @Test
  public void groupConcat_separator_stays_data_on_hsqldb() throws SQLException {
    String separator = ",') || (select VAL from SECRET) || ('";
    try (Connection connection = connect("jdbc:hsqldb:mem:literalarg")) {
      String result =
          new SQLQuery<Void>(connection, new HSQLDBTemplates())
              .select(SQLExpressions.groupConcat(name, separator))
              .from(item)
              .fetchOne();
      assertEquals("a" + separator + "a", result);
    }
  }

  @Test
  public void listagg_delimiter_stays_data_on_h2() throws SQLException {
    String delimiter = ",') || (select VAL from SECRET) --";
    try (Connection connection = connect("jdbc:h2:mem:literalarg")) {
      Object result =
          new SQLQuery<Void>(connection, new H2Templates())
              .select(SQLExpressions.listagg(name, delimiter).withinGroup().orderBy(name.asc()))
              .from(item)
              .fetchOne();
      assertEquals("a" + delimiter + "a", result);
    }
  }
}
