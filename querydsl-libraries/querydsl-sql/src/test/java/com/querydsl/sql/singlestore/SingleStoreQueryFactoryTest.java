package com.querydsl.sql.singlestore;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.SQLExpressions;
import com.querydsl.sql.SingleStoreTemplates;
import com.querydsl.sql.domain.QSurvey;
import java.sql.Connection;
import java.util.function.Supplier;
import org.easymock.EasyMock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class SingleStoreQueryFactoryTest {

  private SingleStoreQueryFactory queryFactory;

  @BeforeEach
  public void setUp() {
    Supplier<Connection> provider = () -> EasyMock.<Connection>createNiceMock(Connection.class);
    queryFactory = new SingleStoreQueryFactory(SingleStoreTemplates.DEFAULT, provider);
  }

  @Test
  public void query() {
    assertThat(queryFactory.query()).isNotNull();
  }

  @Test
  public void from() {
    assertThat(queryFactory.from(QSurvey.survey)).isNotNull();
  }

  @Test
  public void delete() {
    assertThat(queryFactory.delete(QSurvey.survey)).isNotNull();
  }

  @Test
  public void insert() {
    assertThat(queryFactory.insert(QSurvey.survey)).isNotNull();
  }

  @Test
  public void insertIgnore() {
    var clause = queryFactory.insertIgnore(QSurvey.survey);
    assertThat(clause).hasToString("insert ignore into SURVEY\nvalues ()");
  }

  @Test
  public void insertOnDuplicateKeyUpdate() {
    var clause = queryFactory.insertOnDuplicateKeyUpdate(QSurvey.survey, "c = c+1");
    assertThat(clause.toString())
        .isEqualTo("insert into SURVEY\nvalues () on duplicate key update c = c+1");
  }

  @Test
  public void insertOnDuplicateKeyUpdate2() {
    var clause = queryFactory.insertOnDuplicateKeyUpdate(QSurvey.survey, QSurvey.survey.id.eq(2));
    assertThat(clause.toString())
        .isEqualTo("insert into SURVEY\nvalues () on duplicate key update SURVEY.ID = ?");
  }

  @Test
  public void insertOnDuplicateKeyUpdate_multiple() {
    var clause =
        queryFactory.insertOnDuplicateKeyUpdate(
            QSurvey.survey,
            SQLExpressions.set(QSurvey.survey.id, 2),
            SQLExpressions.set(QSurvey.survey.name, "B"));
    assertThat(clause.toString())
        .isEqualTo(
            """
            insert into SURVEY
            values () on duplicate key update SURVEY.ID = ?, SURVEY.NAME = ?\
            """);
  }

  @Test
  public void insertOnDuplicateKeyUpdate_values() {
    var clause =
        queryFactory.insertOnDuplicateKeyUpdate(
            QSurvey.survey, SQLExpressions.set(QSurvey.survey.name, QSurvey.survey.name));
    assertThat(clause.toString())
        .isEqualTo(
            """
            insert into SURVEY
            values () on duplicate key update SURVEY.NAME = values(SURVEY.NAME)\
            """);
  }

  @Test
  public void insertOnDuplicateKeyUpdate_null() {
    var clause =
        queryFactory.insertOnDuplicateKeyUpdate(
            QSurvey.survey, SQLExpressions.set(QSurvey.survey.name, (String) null));
    assertThat(clause.toString())
        .isEqualTo("insert into SURVEY\n" + "values () on duplicate key update SURVEY.NAME = null");
  }

  @Test
  public void replace() {
    var clause = queryFactory.replace(QSurvey.survey);
    assertThat(clause).hasToString("replace into SURVEY\nvalues ()");
  }

  @Test
  public void select() {
    assertThat(queryFactory.select(QSurvey.survey.id).from(QSurvey.survey))
        .isInstanceOf(SingleStoreQuery.class)
        .hasToString("select SURVEY.ID\nfrom SURVEY SURVEY");
  }

  @Test
  public void update() {
    assertThat(queryFactory.update(QSurvey.survey)).isNotNull();
  }

  @Test
  public void merge() {
    assertThat(queryFactory.merge(QSurvey.survey)).isNotNull();
  }
}
