package com.querydsl.sql.cockroachdb;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.PathMetadataFactory;
import com.querydsl.core.types.dsl.DateExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.CockroachDBTemplates;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.Connections;
import com.querydsl.sql.DatePart;
import com.querydsl.sql.Keywords;
import com.querydsl.sql.RelationalPathBase;
import com.querydsl.sql.SQLExpressions;
import com.querydsl.sql.SQLTemplatesRegistry;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.CockroachDB")
class CockroachDBIntegrationTest {

  private static final QItem item = new QItem("item");

  private Connection conn;

  private CockroachDBQueryFactory queryFactory;

  @BeforeEach
  void setUp() throws SQLException, ClassNotFoundException {
    conn = Connections.getCockroachDB();
    try (var stmt = conn.createStatement()) {
      stmt.execute("drop table if exists ITEM");
      stmt.execute(
          "create table ITEM (ID int8 primary key default unique_rowid(), NAME varchar(30))");
    }
    queryFactory = new CockroachDBQueryFactory(CockroachDBTemplates.DEFAULT, () -> conn);
  }

  @AfterEach
  void tearDown() throws SQLException {
    conn.close();
  }

  @Test
  void registryDetectsCockroachDB() throws SQLException {
    assertThat(new SQLTemplatesRegistry().getTemplates(conn.getMetaData()))
        .isExactlyInstanceOf(CockroachDBTemplates.class);
  }

  @Test
  void keywordsContainEveryReservedServerKeyword() throws SQLException {
    List<String> serverKeywords = new ArrayList<>();
    try (var stmt = conn.createStatement();
        var rs =
            stmt.executeQuery(
                "select upper(word) from pg_get_keywords() where catcode in ('R', 'C', 'T')")) {
      while (rs.next()) {
        serverKeywords.add(rs.getString(1));
      }
    }

    assertThat(serverKeywords).isNotEmpty();
    assertThat(Keywords.COCKROACHDB).containsAll(serverKeywords);
  }

  @Test
  void datediffMatchesJavaTimeAcrossMonthEndsAndNegativeSpans() {
    var spans =
        List.of(
            List.of("2001-01-31", "2001-02-28"),
            List.of("2001-02-28", "2001-01-31"),
            List.of("2001-01-10", "2001-02-10"),
            List.of("2001-02-10", "2001-01-10"),
            List.of("2000-02-29", "2001-02-28"),
            List.of("2001-03-15", "1999-03-16"),
            List.of("1970-01-10", "2000-02-10"));
    for (List<String> span : spans) {
      var start = LocalDate.parse(span.get(0));
      var end = LocalDate.parse(span.get(1));
      assertThat(datediff(DatePart.year, start, end))
          .as("years %s", span)
          .isEqualTo(ChronoUnit.YEARS.between(start, end));
      assertThat(datediff(DatePart.month, start, end))
          .as("months %s", span)
          .isEqualTo(ChronoUnit.MONTHS.between(start, end));
      assertThat(datediff(DatePart.day, start, end))
          .as("days %s", span)
          .isEqualTo(ChronoUnit.DAYS.between(start, end));
      assertThat(datediff(DatePart.hour, start, end))
          .as("hours %s", span)
          .isEqualTo(ChronoUnit.HOURS.between(start.atStartOfDay(), end.atStartOfDay()));
    }
  }

  private long datediff(DatePart datePart, LocalDate start, LocalDate end) {
    return queryFactory
        .select(SQLExpressions.datediff(datePart, dateLiteral(start), dateLiteral(end)))
        .fetchOne();
  }

  private static DateExpression<LocalDate> dateLiteral(LocalDate date) {
    return Expressions.dateTemplate(LocalDate.class, "date '" + date + "'");
  }

  @Test
  void insertReturnsGeneratedKey() {
    Long id = queryFactory.insert(item).set(item.name, "a").executeWithKey(item.id);

    assertThat(id).isNotNull();
    assertThat(queryFactory.select(item.name).from(item).where(item.id.eq(id)).fetchOne())
        .isEqualTo("a");
  }

  @Test
  void batchInsertReturnsGeneratedKeys() {
    var insert = queryFactory.insert(item);
    insert.set(item.name, "a").addBatch();
    insert.set(item.name, "b").addBatch();
    insert.set(item.name, "c").addBatch();

    List<Long> ids = insert.executeWithKeys(item.id);

    assertThat(ids).hasSize(3).doesNotContainNull();
    assertThat(new HashSet<>(ids)).hasSize(3);
    assertThat(queryFactory.select(item.id).from(item).fetchCount()).isEqualTo(3);
  }

  @Test
  void updateAndDelete() {
    Long id = queryFactory.insert(item).set(item.name, "a").executeWithKey(item.id);
    queryFactory.insert(item).set(item.name, "b").execute();

    assertThat(queryFactory.update(item).set(item.name, "z").where(item.id.eq(id)).execute())
        .isEqualTo(1);
    assertThat(queryFactory.select(item.name).from(item).where(item.id.eq(id)).fetchOne())
        .isEqualTo("z");

    assertThat(queryFactory.delete(item).where(item.name.eq("b")).execute()).isEqualTo(1);
    assertThat(queryFactory.select(item.name).from(item).fetch()).containsExactly("z");
  }

  @Test
  void upsertInsertsThenOverwrites() {
    assertThat(queryFactory.upsert(item).set(item.id, 1L).set(item.name, "a").execute())
        .isEqualTo(1);
    assertThat(queryFactory.upsert(item).set(item.id, 1L).set(item.name, "b").execute())
        .isEqualTo(1);

    assertThat(queryFactory.select(item.name).from(item).fetch()).containsExactly("b");
  }

  @Test
  void upsertBatchOverwritesExistingRowAndInsertsNewRow() {
    queryFactory.insert(item).set(item.id, 1L).set(item.name, "a").execute();

    var upsert = queryFactory.upsert(item);
    upsert.set(item.id, 1L).set(item.name, "x").addBatch();
    upsert.set(item.id, 2L).set(item.name, "y").addBatch();
    upsert.execute();

    assertThat(queryFactory.select(item.name).from(item).orderBy(item.id.asc()).fetch())
        .containsExactly("x", "y");
  }

  @Test
  void mergeInsertsThenUpdates() {
    queryFactory.merge(item).keys(item.id).set(item.id, 1L).set(item.name, "a").execute();
    queryFactory.merge(item).keys(item.id).set(item.id, 1L).set(item.name, "b").execute();

    assertThat(queryFactory.select(item.name).from(item).fetch()).containsExactly("b");
  }

  @Test
  void asOfSystemTimeReadsHistoricalData() throws Exception {
    queryFactory.insert(item).set(item.name, "before").execute();
    Timestamp snapshotTimestamp;
    try (var stmt = conn.createStatement();
        var rs = stmt.executeQuery("select now()")) {
      rs.next();
      snapshotTimestamp = rs.getTimestamp(1);
    }
    Thread.sleep(50);
    queryFactory.insert(item).set(item.name, "after").execute();

    assertThat(
            queryFactory
                .select(item.name)
                .from(item)
                .asOfSystemTime(snapshotTimestamp.toInstant())
                .fetch())
        .containsExactly("before");
    assertThat(queryFactory.select(item.name).from(item).orderBy(item.name.asc()).fetch())
        .containsExactly("after", "before");
  }

  @Test
  void asOfSystemTimeAcceptsRelativeIntervalString() throws Exception {
    queryFactory.insert(item).set(item.name, "a").execute();
    Thread.sleep(50);

    assertThat(
            queryFactory
                .select(item.name)
                .from(item)
                .asOfSystemTime("-1ms")
                .where(item.name.eq("a"))
                .fetch())
        .containsExactly("a");
  }

  @Test
  void lockingClausesAndDistinctOnRunOnServer() {
    queryFactory.insert(item).set(item.name, "a").execute();
    queryFactory.insert(item).set(item.name, "a").execute();

    assertThat(queryFactory.select(item.id).from(item).forShare().of(item).noWait().fetch())
        .hasSize(2);
    assertThat(queryFactory.select(item.name).from(item).forUpdate().fetch()).hasSize(2);
    assertThat(queryFactory.select(item.name).from(item).distinctOn(item.name).fetch())
        .containsExactly("a");
  }

  static class QItem extends RelationalPathBase<QItem> {

    private static final long serialVersionUID = 1L;

    final NumberPath<Long> id = createNumber("id", Long.class);

    final StringPath name = createString("name");

    QItem(String variable) {
      super(QItem.class, PathMetadataFactory.forVariable(variable), "public", "ITEM");
      addMetadata(id, ColumnMetadata.named("ID"));
      addMetadata(name, ColumnMetadata.named("NAME"));
    }
  }
}
