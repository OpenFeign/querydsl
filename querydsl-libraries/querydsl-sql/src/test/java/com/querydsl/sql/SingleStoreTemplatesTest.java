package com.querydsl.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryException;
import com.querydsl.core.types.dsl.Expressions;
import java.sql.Types;
import org.junit.jupiter.api.Test;

public class SingleStoreTemplatesTest extends AbstractSQLTemplatesTest {

  @Override
  protected SQLTemplates createTemplates() {
    return new SingleStoreTemplates();
  }

  @Override
  @Test
  public void union() {
    var union =
        query.union(
            SQLExpressions.select(Expressions.ONE.as(Expressions.path(Integer.class, "col1"))),
            SQLExpressions.select(Expressions.TWO),
            SQLExpressions.select(Expressions.THREE));
    assertThat(union.toString())
        .isEqualTo(
            """
            select * from (select * from ((select 1 as col1 from dual)
            union
            (select 2 from dual)) as union_
            union
            (select 3 from dual)) as union_\
            """);
  }

  @Test
  public void keywords() {
    assertThat(SingleStoreTemplates.DEFAULT.quoteIdentifier("shard")).isEqualTo("`shard`");
    assertThat(SingleStoreTemplates.DEFAULT.quoteIdentifier("test")).isEqualTo("test");
  }

  @Test
  public void quoting() {
    query.from(survey1).select(survey1.name.as("shard"));
    assertThat(query.toString()).isEqualTo("select survey1.NAME as `shard` from SURVEY survey1");
  }

  @Test
  public void forShare_notSupported() {
    assertThat(SingleStoreTemplates.DEFAULT.isForShareSupported()).isFalse();
    assertThatThrownBy(() -> query.from(survey1).forShare()).isInstanceOf(QueryException.class);
  }

  @Test
  public void forShare_fallsBackToForUpdate() {
    query.from(survey1).forShare(true);
    assertThat(query.toString()).isEqualTo("from SURVEY survey1\nfor update");
  }

  @Test
  public void limitOffset() {
    query.from(survey1).limit(5).offset(10);
    assertThat(query.toString()).isEqualTo("from SURVEY survey1 limit ? offset ?");
  }

  @Test
  public void startsWith_withoutEscapeClause() {
    query.from(survey1).where(survey1.name.startsWith("a"), survey1.name.contains("b"));
    assertThat(query.toString())
        .isEqualTo("from SURVEY survey1 where survey1.NAME like ? and survey1.NAME like ?");
  }

  @Test
  public void customEscape_rejected() {
    assertThatThrownBy(() -> SingleStoreTemplates.builder().escape('!').build())
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  public void timestampLiteral() {
    assertThat(
            SingleStoreTemplates.DEFAULT.serialize("2000-02-10 10:11:12.123456", Types.TIMESTAMP))
        .isEqualTo("timestamp('2000-02-10 10:11:12.123456')");
  }
}
