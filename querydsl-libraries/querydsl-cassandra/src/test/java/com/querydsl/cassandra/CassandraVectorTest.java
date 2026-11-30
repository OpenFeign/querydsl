package com.querydsl.cassandra;

import static com.querydsl.cassandra.CqlVectorExpressions.similarityCosine;
import static com.querydsl.cassandra.CqlVectorExpressions.similarityDotProduct;
import static com.querydsl.cassandra.CqlVectorExpressions.similarityEuclidean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.config.DefaultDriverOption;
import com.datastax.oss.driver.api.core.config.DriverConfigLoader;
import com.querydsl.cassandra.domain.QVectorDocument;
import com.querydsl.cassandra.domain.VectorDocument;
import com.querydsl.core.QueryException;
import java.net.InetSocketAddress;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.Cassandra")
class CassandraVectorTest {

  private static final QVectorDocument document = QVectorDocument.vectorDocument;

  private static final float[] QUERY_EMBEDDING = {1, 0, 0};

  private static CqlSession session;

  private static CassandraQueryFactory factory;

  @BeforeAll
  static void createIndexedTableAndInsertDocuments() throws InterruptedException {
    session =
        CqlSession.builder()
            .addContactPoint(new InetSocketAddress("localhost", 9042))
            .withLocalDatacenter("datacenter1")
            .withConfigLoader(
                DriverConfigLoader.programmaticBuilder()
                    .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(30))
                    .build())
            .build();
    session.execute(
        "create keyspace if not exists querydsl with replication ="
            + " {'class': 'SimpleStrategy', 'replication_factor': 1}");
    session.execute("use querydsl");
    session.execute("drop table if exists vector_documents");
    session.execute(
        "create table vector_documents (id int primary key, title text, embedding vector<float,"
            + " 3>)");
    session.execute(
        "create index vector_documents_ann on vector_documents (embedding) using 'sai'"
            + " with options = {'similarity_function': 'euclidean'}");
    factory = new CassandraQueryFactory(session);
    factory
        .insert(document)
        .populate(new VectorDocument(1, "x-axis", new float[] {1, 0, 0}))
        .execute();
    factory
        .insert(document)
        .populate(new VectorDocument(2, "y-axis", new float[] {0, 1, 0}))
        .execute();
    factory
        .insert(document)
        .populate(new VectorDocument(3, "near x-axis", new float[] {0.9f, 0.1f, 0}))
        .execute();
    factory
        .insert(document)
        .populate(new VectorDocument(4, "diagonal", new float[] {2, 2, 2}))
        .execute();
    awaitQueryableIndex();
  }

  private static void awaitQueryableIndex() throws InterruptedException {
    for (var attempt = 0; attempt < 60; attempt++) {
      var index =
          session
              .execute(
                  "select is_queryable from system_views.sai_column_indexes where keyspace_name ="
                      + " 'querydsl' and index_name = 'vector_documents_ann'")
              .one();
      if (index != null && index.getBoolean(0)) {
        return;
      }
      Thread.sleep(500);
    }
    throw new IllegalStateException("SAI index vector_documents_ann did not become queryable");
  }

  @AfterAll
  static void dropTableAndDisconnect() {
    session.execute("drop table if exists vector_documents");
    session.close();
  }

  @Test
  void selectEmbeddingReturnsInsertedFloats() {
    var embedding =
        factory.select(document.embedding).from(document).where(document.id.eq(3)).fetchOne();

    assertThat(embedding).containsExactly(0.9f, 0.1f, 0f);
  }

  @Test
  void selectEntityReadsVectorIntoRecord() {
    var diagonal = factory.selectFrom(document).where(document.id.eq(4)).fetchOne();

    assertThat(diagonal.title()).isEqualTo("diagonal");
    assertThat(diagonal.embedding()).containsExactly(2f, 2f, 2f);
  }

  @Test
  void annOrderingReturnsNearestNeighbours() {
    var titles =
        factory
            .select(document.title)
            .from(document)
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(3)
            .fetch();

    assertThat(titles).containsExactly("x-axis", "near x-axis", "y-axis");
  }

  @Test
  void annOrderingWithinPartition() {
    var titles =
        factory
            .select(document.title)
            .from(document)
            .where(document.id.eq(2))
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(3)
            .fetch();

    assertThat(titles).containsExactly("y-axis");
  }

  @Test
  void similarityScoresOfSingleDocument() {
    var scores =
        factory
            .select(
                similarityCosine(document.embedding, QUERY_EMBEDDING),
                similarityEuclidean(document.embedding, QUERY_EMBEDDING),
                similarityDotProduct(document.embedding, QUERY_EMBEDDING))
            .from(document)
            .where(document.id.eq(2))
            .fetchOne();

    assertThat(scores.get(0, Float.class)).isCloseTo(0.5f, within(1e-6f));
    assertThat(scores.get(1, Float.class)).isCloseTo(1 / 3f, within(1e-6f));
    assertThat(scores.get(2, Float.class)).isCloseTo(0.5f, within(1e-6f));
  }

  @Test
  void annOrderingAlongsideSimilarityScore() {
    var nearest =
        factory
            .select(document.title, similarityEuclidean(document.embedding, QUERY_EMBEDDING))
            .from(document)
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(1)
            .fetchOne();

    assertThat(nearest.get(0, String.class)).isEqualTo("x-axis");
    assertThat(nearest.get(1, Float.class)).isEqualTo(1f);
  }

  @Test
  void annOrderingOnUnindexedFilterIsRejectedByCassandra() {
    var query =
        factory
            .select(document.title)
            .from(document)
            .where(document.title.eq("x-axis"))
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(1);

    assertThatThrownBy(query::fetch)
        .isInstanceOf(QueryException.class)
        .hasMessageContaining("requires all restricted column(s) to be indexed");
  }
}
