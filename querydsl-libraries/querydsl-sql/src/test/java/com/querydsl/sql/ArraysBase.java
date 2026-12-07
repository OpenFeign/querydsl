package com.querydsl.sql;

import static com.querydsl.core.Target.HSQLDB;
import static com.querydsl.core.Target.POSTGRESQL;
import static com.querydsl.sql.SQLArrayExpressions.arrayAgg;
import static com.querydsl.sql.SQLArrayExpressions.unnest;
import static com.querydsl.sql.domain.QArrayRows.arrayRows;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.testutil.ExcludeIn;
import com.querydsl.core.testutil.IncludeIn;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class ArraysBase extends AbstractBaseTest {

  private static final NumberPath<Integer> tag = Expressions.numberPath(Integer.class, "tag");

  @BeforeEach
  public void createArrayRows() throws SQLException {
    dropArrayRows();
    try (var stmt = connection.createStatement()) {
      stmt.execute(
          """
          create table "ARRAY_ROWS" (
          "ID" integer primary key, "TAGS" integer array, "NAMES" varchar(20) array)\
          """);
    }
    insert(arrayRows)
        .values(1, new Integer[] {1, 2, 3}, new String[] {"a", "b"})
        .addBatch()
        .values(2, new Integer[] {3, 4}, new String[] {"c"})
        .addBatch()
        .values(3, new Integer[] {5}, new String[] {})
        .addBatch()
        .execute();
  }

  @AfterEach
  public void dropArrayRows() throws SQLException {
    try (var stmt = connection.createStatement()) {
      stmt.execute("drop table if exists \"ARRAY_ROWS\"");
    }
  }

  @Test
  public void fetchArrayColumn() {
    assertThat(query().select(arrayRows.tags).from(arrayRows).where(arrayRows.id.eq(1)).fetchOne())
        .containsExactly(1, 2, 3);
  }

  @Test
  public void elementAccessIsOneBased() {
    assertThat(
            query()
                .select(arrayRows.tags.element(1))
                .from(arrayRows)
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(1, 3, 5);
  }

  @Test
  public void cardinality() {
    assertThat(
            query()
                .select(arrayRows.tags.cardinality())
                .from(arrayRows)
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(3, 2, 1);
  }

  @Test
  public void anyAndAll() {
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.id.eq(arrayRows.tags.any()))
                .fetch())
        .containsExactly(1);
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.id.lt(arrayRows.tags.all()))
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(2, 3);
  }

  @Test
  @ExcludeIn(HSQLDB)
  public void anyOfArrayParameter() {
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.id.eq(SQLArrayExpressions.any(new Integer[] {2, 3, 9})))
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(2, 3);
  }

  @Test
  @ExcludeIn(HSQLDB)
  public void append() {
    assertThat(
            query()
                .select(arrayRows.tags.append(9))
                .from(arrayRows)
                .where(arrayRows.id.eq(2))
                .fetchOne())
        .containsExactly(3, 4, 9);
  }

  @Test
  public void concat() {
    assertThat(
            query()
                .select(arrayRows.tags.concat(arrayRows.tags))
                .from(arrayRows)
                .where(arrayRows.id.eq(2))
                .fetchOne())
        .containsExactly(3, 4, 3, 4);
  }

  @Test
  public void arrayAggregation() {
    assertThat(
            query().select(arrayAgg(arrayRows.id, arrayRows.id.desc())).from(arrayRows).fetchOne())
        .containsExactly(3, 2, 1);
    assertThat(query().select(arrayAgg(arrayRows.id).cardinality()).from(arrayRows).fetchOne())
        .isEqualTo(3);
  }

  @Test
  @ExcludeIn(HSQLDB)
  public void unnestArrayParameter() {
    assertThat(
            query().select(tag).from(unnest(new Integer[] {7, 8}, tag)).orderBy(tag.asc()).fetch())
        .containsExactly(7, 8);
  }

  @Test
  @IncludeIn({POSTGRESQL, HSQLDB})
  public void unnestCorrelatedColumn() {
    assertThat(
            query()
                .select(tag)
                .from(arrayRows)
                .crossJoin(unnest(arrayRows.tags, tag))
                .where(arrayRows.id.eq(1))
                .orderBy(tag.asc())
                .fetch())
        .containsExactly(1, 2, 3);
  }

  @Test
  @IncludeIn(POSTGRESQL)
  public void lateralUnnest() {
    assertThat(
            query()
                .select(arrayRows.id, tag)
                .from(arrayRows)
                .crossJoin(unnest(arrayRows.tags, tag))
                .lateral()
                .where(tag.gt(2))
                .orderBy(tag.asc())
                .fetch()
                .stream()
                .map(row -> row.get(arrayRows.id) + ":" + row.get(tag))
                .toList())
        .containsExactly("1:3", "2:3", "2:4", "3:5");
  }

  @Test
  @IncludeIn(POSTGRESQL)
  public void containmentAndOverlap() {
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.tags.contains(new Integer[] {3, 4}))
                .fetch())
        .containsExactly(2);
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.tags.containedBy(new Integer[] {1, 2, 3, 4}))
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(1, 2);
    assertThat(
            query()
                .select(arrayRows.id)
                .from(arrayRows)
                .where(arrayRows.tags.overlaps(new Integer[] {4, 5}))
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(2, 3);
  }

  @Test
  @IncludeIn(POSTGRESQL)
  public void arrayLength() {
    assertThat(
            query()
                .select(arrayRows.names.length(1))
                .from(arrayRows)
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(2, 1, null);
  }

  @Test
  public void stringArrayCardinality() {
    assertThat(
            query()
                .select(arrayRows.names.cardinality())
                .from(arrayRows)
                .orderBy(arrayRows.id.asc())
                .fetch())
        .containsExactly(2, 1, 0);
  }
}
