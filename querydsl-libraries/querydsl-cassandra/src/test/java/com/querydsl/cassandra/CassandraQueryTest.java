package com.querydsl.cassandra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import com.querydsl.cassandra.domain.Account;
import com.querydsl.cassandra.domain.Event;
import com.querydsl.cassandra.domain.Event.Status;
import com.querydsl.cassandra.domain.QAccount;
import com.querydsl.cassandra.domain.QEvent;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.QueryException;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Expressions;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.Cassandra")
class CassandraQueryTest {

  private static final QEvent event = QEvent.event;

  private static final QAccount account = QAccount.account;

  private static final Instant FIRST_EVENT_CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

  private static CqlSession session;

  private static CassandraQueryFactory factory;

  @BeforeAll
  static void connect() {
    var config =
        DriverConfigLoader.programmaticBuilder()
            .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(30))
            .build();
    session =
        CqlSession.builder()
            .addContactPoint(new InetSocketAddress("localhost", 9042))
            .withLocalDatacenter("datacenter1")
            .withConfigLoader(config)
            .build();
    session.execute(
        "create keyspace if not exists querydsl with replication ="
            + " {'class': 'SimpleStrategy', 'replication_factor': 1}");
    session.execute("use querydsl");
    session.execute(
        "create table if not exists events (tenant text, bucket int, created_at timestamp, seq"
            + " int, title text, score int, status text, tags list<text>, codes set<int>,"
            + " attributes map<text, int>, owner_name text,"
            + " primary key ((tenant, bucket), created_at, seq))");
    session.execute(
        "create table if not exists \"account\" (\"email\" text primary key, \"displayName\""
            + " text, \"logins\" int)");
    session.close();
    session =
        CqlSession.builder()
            .addContactPoint(new InetSocketAddress("localhost", 9042))
            .withLocalDatacenter("datacenter1")
            .withConfigLoader(config)
            .withKeyspace("querydsl")
            .build();
    factory = new CassandraQueryFactory(session);
  }

  @AfterAll
  static void disconnect() {
    session.close();
  }

  @BeforeEach
  void seed() {
    session.execute("truncate events");
    session.execute("truncate \"account\"");
    for (var i = 0; i < 5; i++) {
      var seededEvent =
          new Event("acme", 1, FIRST_EVENT_CREATED_AT.plus(i, ChronoUnit.MINUTES), i, "title" + i);
      seededEvent.setScore(i * 10);
      seededEvent.setStatus(i % 2 == 0 ? Status.OPEN : Status.CLOSED);
      seededEvent.setTags(List.of("t" + i, "all"));
      seededEvent.setCodes(Set.of(i));
      seededEvent.setAttributes(Map.of("k" + i, i));
      seededEvent.setOwner("owner" + i);
      factory.insert(event).populate(seededEvent).execute();
    }
    factory
        .insert(event)
        .populate(new Event("acme", 2, FIRST_EVENT_CREATED_AT, 0, "other"))
        .execute();
  }

  @Test
  void selectEntities() {
    var events =
        factory
            .selectFrom(event)
            .where(event.tenant.eq("acme"), event.bucket.eq(1))
            .orderBy(event.createdAt.desc())
            .fetch();

    assertThat(events).extracting(Event::getSeq).containsExactly(4, 3, 2, 1, 0);
    var first = events.get(0);
    assertThat(first.getTitle()).isEqualTo("title4");
    assertThat(first.getStatus()).isEqualTo(Status.OPEN);
    assertThat(first.getTags()).containsExactly("t4", "all");
    assertThat(first.getCodes()).containsExactly(4);
    assertThat(first.getAttributes()).containsExactly(Map.entry("k4", 4));
    assertThat(first.getOwner()).isEqualTo("owner4");
    assertThat(first.getCreatedAt()).isEqualTo(FIRST_EVENT_CREATED_AT.plus(4, ChronoUnit.MINUTES));
  }

  @Test
  void clusteringSliceAndProjection() {
    var titles =
        factory
            .select(event.title)
            .from(event)
            .where(
                event.tenant.eq("acme"),
                event.bucket.in(1, 2),
                event.createdAt.between(
                    FIRST_EVENT_CREATED_AT.plus(1, ChronoUnit.MINUTES),
                    FIRST_EVENT_CREATED_AT.plus(3, ChronoUnit.MINUTES)))
            .fetch();

    assertThat(titles).containsExactlyInAnyOrder("title1", "title2", "title3");
  }

  @Test
  void tupleAggregatesAndGroupBy() {
    var rows =
        factory
            .select(event.bucket, event.score.max(), event.seq.count())
            .from(event)
            .where(event.tenant.eq("acme"), event.bucket.in(1, 2))
            .groupBy(event.tenant, event.bucket)
            .fetch();

    assertThat(rows)
        .extracting(
            row ->
                Arrays.asList(
                    row.get(0, Integer.class), row.get(1, Integer.class), row.get(2, Long.class)))
        .containsExactlyInAnyOrder(Arrays.asList(1, 40, 5L), Arrays.asList(2, null, 1L));
  }

  @Test
  void entityNextToOtherExpressions() {
    var rows =
        factory
            .select(event, event.title)
            .from(event)
            .where(event.tenant.eq("acme"), event.bucket.eq(2))
            .fetch();

    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).get(event).getTitle()).isEqualTo("other");
    assertThat(rows.get(0).get(event.title)).isEqualTo("other");
  }

  @Test
  void constructorProjectionNestingTheEntity() {
    var rows =
        factory
            .select(Projections.constructor(Labeled.class, event.title, event))
            .from(event)
            .where(event.tenant.eq("acme"), event.bucket.eq(2))
            .fetch();

    assertThat(rows)
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.label()).isEqualTo("other");
              assertThat(row.event().getSeq()).isEqualTo(0);
            });
  }

  @Test
  void pagingStateFromAnotherStatementIsRejected() {
    var page =
        factory
            .select(event.seq)
            .from(event)
            .where(event.tenant.eq("acme"), event.bucket.eq(1))
            .fetchPage(2);
    var other =
        factory.select(event.title).from(event).where(event.tenant.eq("acme"), event.bucket.eq(1));

    assertThatThrownBy(() -> other.fetchPage(2, page.safePagingState()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fetchVariants() {
    var partition = factory.selectFrom(event).where(event.tenant.eq("acme"), event.bucket.eq(1));

    assertThat(partition.fetchCount()).isEqualTo(5);
    assertThat(partition.fetchFirst().getSeq()).isEqualTo(0);
    assertThat(partition.stream().map(Event::getTitle)).hasSize(5);
    assertThatThrownBy(partition::fetchOne).isInstanceOf(NonUniqueResultException.class);
    assertThat(
            factory
                .selectFrom(event)
                .where(event.tenant.eq("acme"), event.bucket.eq(2))
                .fetchOne()
                .getTitle())
        .isEqualTo("other");
    assertThat(
            factory
                .selectFrom(event)
                .where(event.tenant.eq("nobody"), event.bucket.eq(1))
                .fetchOne())
        .isNull();
  }

  @Test
  void paging() {
    var query =
        factory.select(event.seq).from(event).where(event.tenant.eq("acme"), event.bucket.eq(1));
    var seen = new ArrayList<Integer>();
    var page = query.fetchPage(2);
    seen.addAll(page.results());
    while (page.hasNext()) {
      page = query.fetchPage(2, page.safePagingState());
      assertThat(page.results().size()).isLessThanOrEqualTo(2);
      seen.addAll(page.results());
    }
    assertThat(seen).containsExactly(0, 1, 2, 3, 4);
  }

  @Test
  void filteringOnRegularColumnNeedsAllowFiltering() {
    var query = factory.select(event.seq).from(event).where(event.score.gt(15));

    assertThatThrownBy(query::fetch)
        .isInstanceOf(QueryException.class)
        .hasMessageContaining("[select seq from events where score > ?]")
        .hasMessageContaining("ALLOW FILTERING");

    assertThat(query.allowFiltering().fetch()).containsExactlyInAnyOrder(2, 3, 4);
  }

  @Test
  void collectionFilters() {
    assertThat(
            factory
                .select(event.seq)
                .from(event)
                .where(event.tags.contains("t3"))
                .allowFiltering()
                .fetch())
        .containsExactly(3);
    assertThat(
            factory
                .select(event.seq)
                .from(event)
                .where(event.attributes.containsKey("k2"), event.attributes.containsValue(2))
                .allowFiltering()
                .fetch())
        .containsExactly(2);
  }

  @Test
  void recordEntityWithQuotedNames() {
    factory.insert(account).populate(new Account("a@b.c", "Alice", 3)).execute();

    assertThat(factory.selectFrom(account).where(account.email.eq("a@b.c")).fetchOne())
        .isEqualTo(new Account("a@b.c", "Alice", 3));
  }

  @Test
  void lightweightTransactions() {
    var duplicate = new Event("acme", 1, FIRST_EVENT_CREATED_AT, 0, "duplicate");
    assertThat(factory.insert(event).populate(duplicate).ifNotExists().execute()).isFalse();

    assertThat(updateRow0().set(event.title, "changed").onlyIf(event.score.gt(100)).execute())
        .isFalse();
    assertThat(updateRow0().set(event.title, "changed").onlyIf(event.score.eq(0)).execute())
        .isTrue();
    assertThat(fetchTitleAtSeq(0)).isEqualTo("changed");

    assertThat(
            factory
                .update(event)
                .set(event.title, "ghost")
                .where(
                    event.tenant.eq("acme"),
                    event.bucket.eq(9),
                    event.createdAt.eq(FIRST_EVENT_CREATED_AT),
                    event.seq.eq(0))
                .ifExists()
                .execute())
        .isFalse();
  }

  @Test
  void collectionAndNotEqualsConditions() {
    var tagsEq =
        Expressions.predicate(Ops.EQ, event.tags, Expressions.constant(List.of("t0", "all")));
    assertThat(
            updateRow0().set(event.title, "x").onlyIf(tagsEq, event.title.ne("title0")).execute())
        .isFalse();
    assertThat(updateRow0().set(event.title, "x").onlyIf(tagsEq, event.title.ne("other")).execute())
        .isTrue();
    assertThat(fetchTitleAtSeq(0)).isEqualTo("x");
  }

  @Test
  void ttlAndTimestamp() {
    var timestamp = (System.currentTimeMillis() + 60_000) * 1_000;
    updateRow0().set(event.title, "expiring").usingTtl(3600).usingTimestamp(timestamp).execute();

    var row =
        factory
            .select(
                Expressions.numberTemplate(Integer.class, "ttl({0})", event.title),
                Expressions.numberTemplate(Long.class, "writetime({0})", event.title))
            .from(event)
            .where(isFirstSeededEvent())
            .fetchOne();
    assertThat(row.get(0, Integer.class)).isBetween(3500, 3600);
    assertThat(row.get(1, Long.class)).isEqualTo(timestamp);
  }

  @Test
  void updateCollections() {
    updateRow0().set(event.tags, List.of("x")).set(event.attributes, Map.of("y", 1)).execute();

    var updated = factory.selectFrom(event).where(isFirstSeededEvent()).fetchOne();
    assertThat(updated.getTags()).containsExactly("x");
    assertThat(updated.getAttributes()).containsExactly(Map.entry("y", 1));
  }

  @Test
  void deleteColumnsRowsAndRanges() {
    factory.delete(event).deleteColumns(event.title).where(isFirstSeededEvent()).execute();
    assertThat(fetchTitleAtSeq(0)).isNull();

    factory
        .delete(event)
        .where(
            event.tenant.eq("acme"),
            event.bucket.eq(1),
            event.createdAt.goe(FIRST_EVENT_CREATED_AT.plus(3, ChronoUnit.MINUTES)))
        .execute();
    assertThat(
            factory
                .select(event.seq)
                .from(event)
                .where(event.tenant.eq("acme"), event.bucket.eq(1))
                .fetch())
        .containsExactly(0, 1, 2);

    assertThat(factory.delete(event).where(isFirstSeededEvent()).ifExists().execute()).isTrue();
    factory.delete(event).where(event.tenant.eq("acme"), event.bucket.eq(2)).execute();
    assertThat(
            factory
                .selectFrom(event)
                .where(event.tenant.eq("acme"), event.bucket.in(1, 2))
                .fetchCount())
        .isEqualTo(2);
  }

  @Test
  void cassandraErrorsCarryTheCql() {
    assertThatThrownBy(
            () ->
                factory
                    .update(event)
                    .set(event.title, "x")
                    .where(event.tenant.eq("acme"), event.bucket.eq(1))
                    .execute())
        .isInstanceOf(QueryException.class)
        .hasMessageStartingWith(
            "Cassandra rejected [update events set title = ? where tenant = ? and bucket = ?]");
  }

  private CassandraUpdateClause<Event> updateRow0() {
    return factory.update(event).where(isFirstSeededEvent());
  }

  private static Predicate isFirstSeededEvent() {
    return event
        .tenant
        .eq("acme")
        .and(event.bucket.eq(1))
        .and(event.createdAt.eq(FIRST_EVENT_CREATED_AT))
        .and(event.seq.eq(0));
  }

  private String fetchTitleAtSeq(int seq) {
    return factory
        .select(event.title)
        .from(event)
        .where(
            event.tenant.eq("acme"),
            event.bucket.eq(1),
            event.createdAt.eq(FIRST_EVENT_CREATED_AT.plus(seq, ChronoUnit.MINUTES)),
            event.seq.eq(seq))
        .fetchOne();
  }

  public record Labeled(String label, Event event) {}
}
