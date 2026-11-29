package com.querydsl.sql.cockroachdb;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.domain.QSurvey;
import java.sql.Connection;
import java.util.function.Supplier;
import org.easymock.EasyMock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CockroachDBQueryFactoryTest {

  private CockroachDBQueryFactory queryFactory;

  @BeforeEach
  void setUp() {
    Supplier<Connection> connectionSupplier =
        () -> EasyMock.<Connection>createNiceMock(Connection.class);
    queryFactory = new CockroachDBQueryFactory(CockroachDBTemplates.DEFAULT, connectionSupplier);
  }

  @Test
  void query() {
    assertThat(queryFactory.query()).isInstanceOf(CockroachDBQuery.class);
  }

  @Test
  void from() {
    assertThat(queryFactory.from(QSurvey.survey)).isInstanceOf(CockroachDBQuery.class);
  }

  @Test
  void upsert() {
    var survey = QSurvey.survey;
    var upsert = queryFactory.upsert(survey).set(survey.id, 1).set(survey.name, "Hello");
    assertThat(upsert.toString()).isEqualTo("upsert into SURVEY (ID, NAME)\nvalues (?, ?)");
  }
}
