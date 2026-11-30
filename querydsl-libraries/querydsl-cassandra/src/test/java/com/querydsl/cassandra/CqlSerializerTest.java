package com.querydsl.cassandra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.datastax.oss.driver.api.core.CqlIdentifier;
import com.querydsl.cassandra.CqlColumnMetadata.Role;
import com.querydsl.cassandra.domain.Event.Status;
import com.querydsl.cassandra.domain.QAccount;
import com.querydsl.cassandra.domain.QEvent;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.Param;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CqlSerializerTest {

  private static final QEvent event = QEvent.event;

  private static final Instant FIXED_INSTANT = Instant.parse("2026-01-01T00:00:00Z");

  private CassandraQuery<?> newEventQuery() {
    return new CassandraQuery<Void>(null).from(event);
  }

  @Test
  void generatedMetadata() {
    assertThat(event.getTableName().asCql(true)).isEqualTo("events");
    assertThat(event.getKeyspace()).isEmpty();
    assertThat(event.getPartitionKeyPaths()).containsExactly(event.tenant, event.bucket);
    assertThat(event.getClusteringColumnPaths()).containsExactly(event.createdAt, event.seq);
    assertThat(event.getColumnMetadata(event.createdAt))
        .contains(new CqlColumnMetadata(CqlIdentifier.fromCql("created_at"), Role.CLUSTERING, 0));
    assertThat(event.getColumnMetadata(event.owner).orElseThrow().name().asInternal())
        .isEqualTo("owner_name");
    assertThat(event.getColumnPaths()).hasSize(11);
    assertThat(QAccount.account.getColumnMetadata(QAccount.account.displayName).orElseThrow())
        .isEqualTo(
            new CqlColumnMetadata(CqlIdentifier.fromInternal("displayName"), Role.REGULAR, 0));
  }

  @Test
  void selectEntity() {
    var statement =
        newEventQuery()
            .select(event)
            .where(event.tenant.eq("acme"), event.bucket.eq(1), event.createdAt.gt(FIXED_INSTANT))
            .orderBy(event.createdAt.desc())
            .limit(5)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select attributes, bucket, codes, created_at, owner_name, score, seq, status, tags,"
                + " tenant, title from events where tenant = ? and bucket = ? and created_at > ?"
                + " order by created_at desc limit 5");
    assertThat(statement.getPositionalValues()).containsExactly("acme", 1, FIXED_INSTANT);
  }

  @Test
  void relations() {
    var statement =
        newEventQuery()
            .select(event.title)
            .where(
                event.tenant.in("a", "b"),
                event.bucket.eq(1),
                event.createdAt.between(FIXED_INSTANT, FIXED_INSTANT.plusSeconds(60)),
                event.tags.contains("x"),
                event.attributes.containsKey("k"),
                event.attributes.containsValue(3),
                event.status.eq(Status.OPEN))
            .perPartitionLimit(2)
            .allowFiltering()
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select title from events where tenant in (?, ?) and bucket = ? and created_at >= ?"
                + " and created_at <= ? and tags contains ? and attributes contains key ? and"
                + " attributes contains ? and status = ? per partition limit 2 allow filtering");
    assertThat(statement.getPositionalValues())
        .containsExactly(
            "a", "b", 1, FIXED_INSTANT, FIXED_INSTANT.plusSeconds(60), "x", "k", 3, "OPEN");
  }

  @Test
  void aggregatesAndGroupBy() {
    var statement =
        newEventQuery()
            .select(event.tenant, event.bucket, event.score.max(), event.seq.count())
            .groupBy(event.tenant, event.bucket)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select tenant, bucket, max(score), count(seq) from events group by tenant, bucket");
  }

  @Test
  void quotedNamesAndKeyspace() {
    var account = QAccount.account;
    var statement =
        new CassandraQuery<Void>(null)
            .from(account)
            .select(account.displayName)
            .where(account.email.eq("a@b.c"))
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo("select \"displayName\" from querydsl.account where email = ?");
  }

  @Test
  void unsupportedOperators() {
    List<Predicate> predicates =
        List.of(
            event.title.eq("a").or(event.title.eq("b")),
            event.title.ne("a"),
            event.title.like("a%"),
            event.title.eq("a").not(),
            event.title.isNull(),
            event.title.startsWith("a"));
    for (Predicate predicate : predicates) {
      assertThatThrownBy(() -> newEventQuery().select(event.title).where(predicate).toStatement())
          .isInstanceOf(UnsupportedOperationException.class)
          .hasMessageStartingWith("CQL does not support the");
    }
  }

  @Test
  void orderByAndGroupByNeedKeyColumns() {
    assertThatThrownBy(() -> newEventQuery().orderBy(event.title.asc()).toStatement())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("ORDER BY only accepts [CLUSTERING]");
    assertThatThrownBy(() -> newEventQuery().orderBy(event.tenant.asc()).toStatement())
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> newEventQuery().groupBy(event.title).toStatement())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("GROUP BY only accepts [PARTITION_KEY, CLUSTERING]");
  }

  @Test
  void insert() {
    var statement =
        new CassandraInsertClause<>(null, event)
            .set(event.tenant, "acme")
            .set(event.bucket, 1)
            .set(event.createdAt, FIXED_INSTANT)
            .set(event.seq, 1)
            .set(event.tags, List.of("a"))
            .ifNotExists()
            .usingTtl(60)
            .usingTimestamp(10L)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "insert into events (tenant, bucket, created_at, seq, tags) values (?, ?, ?, ?, ?)"
                + " if not exists using ttl 60 and timestamp 10");
    assertThat(statement.getPositionalValues())
        .containsExactly("acme", 1, FIXED_INSTANT, 1, List.of("a"));
  }

  @Test
  void update() {
    var statement =
        new CassandraUpdateClause<>(null, event)
            .set(event.title, "t")
            .set(event.attributes, Map.of("k", 1))
            .where(event.tenant.eq("acme"), event.bucket.eq(1))
            .where(event.createdAt.eq(FIXED_INSTANT), event.seq.eq(1))
            .onlyIf(event.score.gt(3))
            .usingTtl(5)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "update events using ttl 5 set title = ?, attributes = ? where tenant = ? and"
                + " bucket = ? and created_at = ? and seq = ? if score > ?");
  }

  @Test
  void collectionConstantsAreSingleValuesOutsideIn() {
    var statement =
        new CassandraUpdateClause<>(null, event)
            .set(event.title, "t")
            .where(event.tenant.eq("acme"), event.bucket.in(List.of(1, 2)))
            .where(event.createdAt.eq(FIXED_INSTANT), event.seq.eq(1))
            .onlyIf(
                Expressions.predicate(Ops.EQ, event.tags, Expressions.constant(List.of("a", "b"))),
                event.title.ne("old"))
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "update events set title = ? where tenant = ? and bucket in (?, ?) and created_at = ?"
                + " and seq = ? if tags = ? and title != ?");
    assertThat(statement.getPositionalValues())
        .containsExactly("t", "acme", 1, 2, FIXED_INSTANT, 1, List.of("a", "b"), "old");
  }

  @Test
  void notEqualsOnlyInConditions() {
    assertThatThrownBy(() -> newEventQuery().where(event.title.ne("old")).toStatement())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void updateRejectsKeyColumnsAndPartialPartitionKey() {
    assertThatThrownBy(() -> new CassandraUpdateClause<>(null, event).set(event.seq, 2))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("Primary key column event.seq cannot be set");
    assertThatThrownBy(
            () ->
                new CassandraUpdateClause<>(null, event)
                    .set(event.title, "t")
                    .where(event.tenant.eq("acme"))
                    .toStatement())
        .isInstanceOf(IllegalStateException.class)
        .hasMessage(
            "UPDATE on events must restrict every partition key column with eq or in, missing"
                + " event.bucket");
  }

  @Test
  void delete() {
    var statement =
        new CassandraDeleteClause<>(null, event)
            .deleteColumns(event.title, event.tags)
            .where(
                event.tenant.eq("acme"), event.bucket.in(1, 2), event.createdAt.eq(FIXED_INSTANT))
            .where(event.seq.eq(1))
            .ifExists()
            .usingTimestamp(10L)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "delete title, tags from events using timestamp 10 where tenant = ? and bucket in"
                + " (?, ?) and created_at = ? and seq = ? if exists");
  }

  @Test
  void ifExistsAndConditionsConflict() {
    assertThatThrownBy(
            () -> new CassandraUpdateClause<>(null, event).ifExists().onlyIf(event.score.gt(1)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("IF conditions cannot be combined with IF EXISTS");
    assertThatThrownBy(
            () -> new CassandraDeleteClause<>(null, event).onlyIf(event.score.gt(1)).ifExists())
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("IF EXISTS cannot be combined with IF conditions");
  }

  @Test
  void paramExpressionsAreRejected() {
    assertThatThrownBy(
            () ->
                newEventQuery()
                    .where(event.title.eq(new Param<>(String.class, "title")))
                    .toStatement())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageContaining("Param expressions cannot be bound");
  }

  @Test
  void entityInsideATuple() {
    var statement = newEventQuery().select(event, event.title).toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select attributes, bucket, codes, created_at, owner_name, score, seq, status, tags,"
                + " tenant, title, title from events");
  }

  @Test
  void deleteRequiresPartitionKey() {
    assertThatThrownBy(
            () -> new CassandraDeleteClause<>(null, event).where(event.bucket.eq(1)).toStatement())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("missing event.tenant");
    assertThatThrownBy(() -> new CassandraDeleteClause<>(null, event).deleteColumns(event.tenant))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
