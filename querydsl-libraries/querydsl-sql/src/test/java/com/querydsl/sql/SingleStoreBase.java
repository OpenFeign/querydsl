package com.querydsl.sql;

import static com.querydsl.sql.Constants.employee;
import static com.querydsl.sql.Constants.survey;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryException;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.singlestore.SingleStoreQueryFactory;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class SingleStoreBase extends AbstractBaseTest {

  private SingleStoreQueryFactory queryFactory;

  private void restoreSurveyFixture() {
    delete(survey).execute();
    insert(survey).values(1, "Hello World", "Hello").execute();
  }

  @BeforeEach
  public void setUp() throws SQLException {
    queryFactory = new SingleStoreQueryFactory(configuration, () -> connection);
    restoreSurveyFixture();
  }

  @AfterEach
  public void tearDown() {
    restoreSurveyFixture();
  }

  @Test
  public void registry() throws SQLException {
    assertThat(new SQLTemplatesRegistry().getTemplates(connection.getMetaData()))
        .isInstanceOf(SingleStoreTemplates.class);
  }

  @Test
  public void select() {
    assertThat(queryFactory.select(survey.id).from(survey).fetch()).hasSize(1);
  }

  @Test
  public void insert() {
    assertThat(queryFactory.insert(survey).values(2, "A", "B").execute()).isEqualTo(1);
    assertThat(queryFactory.select(survey.id).from(survey).fetchCount()).isEqualTo(2);
  }

  @Test
  public void insertBatch() {
    var insert = queryFactory.insert(survey);
    insert.set(survey.id, 2).set(survey.name, "A").addBatch();
    insert.set(survey.id, 3).set(survey.name, "B").addBatch();
    assertThat(insert.execute()).isEqualTo(2);
    assertThat(queryFactory.select(survey.id).from(survey).fetchCount()).isEqualTo(3);
  }

  @Test
  public void insertWithKeys() {
    assertThat(queryFactory.insert(survey).set(survey.name, "Generated").executeWithKey(survey.id))
        .isGreaterThan(1);
  }

  @Test
  public void update() {
    assertThat(queryFactory.update(survey).set(survey.name, "Updated").execute()).isEqualTo(1);
    assertThat(queryFactory.select(survey.name).from(survey).fetchOne()).isEqualTo("Updated");
  }

  @Test
  public void updateBatch() {
    queryFactory.insert(survey).values(2, "A", "B").execute();
    var update = queryFactory.update(survey);
    update.set(survey.name, "X").where(survey.id.eq(1)).addBatch();
    update.set(survey.name, "Y").where(survey.id.eq(2)).addBatch();
    assertThat(update.execute()).isEqualTo(2);
    assertThat(queryFactory.select(survey.name).from(survey).orderBy(survey.id.asc()).fetch())
        .containsExactly("X", "Y");
  }

  @Test
  public void updateShardKey_fails() {
    assertThatThrownBy(() -> queryFactory.update(survey).set(survey.id, 5).execute())
        .isInstanceOf(QueryException.class)
        .rootCause()
        .hasMessageContaining("Shard-key-affecting columns cannot be updated");
  }

  @Test
  public void delete() {
    queryFactory.insert(survey).values(2, "A", "B").execute();
    assertThat(queryFactory.delete(survey).where(survey.id.eq(2)).execute()).isEqualTo(1);
    assertThat(queryFactory.select(survey.id).from(survey).fetchCount()).isEqualTo(1);
  }

  @Test
  public void merge() {
    assertThat(
            queryFactory
                .merge(survey)
                .keys(survey.id)
                .set(survey.id, 1)
                .set(survey.name, "Merged")
                .execute())
        .isEqualTo(1);
    assertThat(
            queryFactory
                .merge(survey)
                .keys(survey.id)
                .set(survey.id, 2)
                .set(survey.name, "New")
                .execute())
        .isEqualTo(1);
    assertThat(queryFactory.select(survey.name).from(survey).orderBy(survey.id.asc()).fetch())
        .containsExactly("Merged", "New");
  }

  @Test
  public void insertIgnore() {
    assertThat(
            queryFactory
                .insertIgnore(survey)
                .columns(survey.id, survey.name)
                .values(1, "Ignored")
                .execute())
        .isZero();
    assertThat(queryFactory.select(survey.name).from(survey).fetchOne()).isEqualTo("Hello World");
  }

  @Test
  public void insertOnDuplicateKeyUpdate() {
    queryFactory
        .insertOnDuplicateKeyUpdate(survey, SQLExpressions.set(survey.name2, "Updated"))
        .columns(survey.id, survey.name)
        .values(1, "Hello World")
        .execute();
    assertThat(queryFactory.select(survey.name2).from(survey).fetchOne()).isEqualTo("Updated");
  }

  @Test
  public void replace() {
    queryFactory.replace(survey).columns(survey.id, survey.name).values(1, "Replaced").execute();
    assertThat(queryFactory.select(survey.name).from(survey).fetchOne()).isEqualTo("Replaced");
    assertThat(queryFactory.select(survey.name2).from(survey).fetchOne()).isNull();
  }

  @Test
  public void forUpdate() {
    assertThat(queryFactory.select(survey.id).from(survey).forUpdate().fetch()).hasSize(1);
  }

  @Test
  public void forShare_unsupported() {
    assertThatThrownBy(() -> queryFactory.select(survey.id).from(survey).forShare())
        .isInstanceOf(QueryException.class);
  }

  @Test
  public void forShare_fallbackToForUpdate() {
    assertThat(queryFactory.select(survey.id).from(survey).forShare(true).fetch()).hasSize(1);
  }

  @Test
  public void union_orderBy() {
    var low = query().from(employee).where(employee.id.lt(3)).select(employee.id);
    var high = query().from(employee).where(employee.id.gt(20)).select(employee.id);
    assertThat(query().union(low, high).orderBy(employee.id.desc()).fetch())
        .containsExactly(23, 22, 21, 2, 1);
    assertThat(query().unionAll(low, high).orderBy(employee.id.desc()).fetch())
        .containsExactly(23, 22, 21, 2, 1);
  }

  @Test
  public void timestamp_fractionalSeconds() {
    var timestampText = "2000-02-10 10:11:12.123456";
    var literal =
        Expressions.dateTimeTemplate(
            Timestamp.class,
            configuration.getTemplates().serialize(timestampText, Types.TIMESTAMP));
    assertThat(queryFactory.select(literal).fetchOne()).isEqualTo(Timestamp.valueOf(timestampText));
  }

  @Test
  public void yearWeek_yearBoundary() {
    assertThat(
            queryFactory
                .select(
                    Expressions.asDate(Date.valueOf("2014-01-01")).yearWeek(),
                    Expressions.asDate(Date.valueOf("2016-01-01")).yearWeek(),
                    Expressions.asDate(Date.valueOf("2016-02-10")).yearWeek())
                .fetchOne()
                .toArray())
        .containsExactly(201352, 201552, 201606);
  }
}
