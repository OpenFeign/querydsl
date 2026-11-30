package com.querydsl.cassandra;

import static com.querydsl.cassandra.CqlVectorExpressions.similarityCosine;
import static com.querydsl.cassandra.CqlVectorExpressions.similarityDotProduct;
import static com.querydsl.cassandra.CqlVectorExpressions.similarityEuclidean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.datastax.oss.driver.api.core.data.CqlVector;
import com.querydsl.cassandra.domain.QVectorDocument;
import com.querydsl.cassandra.domain.VectorDocument;
import com.querydsl.vector.VectorPath;
import org.junit.jupiter.api.Test;

class CqlVectorSerializerTest {

  private static final QVectorDocument document = QVectorDocument.vectorDocument;

  private static final float[] QUERY_EMBEDDING = {1, 0, 0.5f};

  private CassandraQuery<?> newDocumentQuery() {
    return new CassandraQuery<Void>(null).from(document);
  }

  @Test
  void floatArrayPropertiesAreGeneratedAsVectorPaths() {
    assertThat(document.embedding).isInstanceOf(VectorPath.class);
  }

  @Test
  void annOrderingBindsTheQueryVector() {
    var statement =
        newDocumentQuery()
            .select(document.title)
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(3)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo("select title from vector_documents order by embedding ann of ? limit 3");
    assertThat(statement.getPositionalValues())
        .containsExactly(CqlVector.newInstance(1f, 0f, 0.5f));
  }

  @Test
  void annOrderingAfterPartitionKeyRestriction() {
    var statement =
        newDocumentQuery()
            .select(document.title)
            .where(document.id.eq(1))
            .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
            .limit(1)
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select title from vector_documents where id = ? order by embedding ann of ? limit 1");
  }

  @Test
  void similarityFunctionsInSelect() {
    var statement =
        newDocumentQuery()
            .select(
                similarityCosine(document.embedding, QUERY_EMBEDDING),
                similarityEuclidean(document.embedding, QUERY_EMBEDDING),
                similarityDotProduct(document.embedding, document.embedding))
            .toStatement();

    assertThat(statement.getQuery())
        .isEqualTo(
            "select similarity_cosine(embedding, ?), similarity_euclidean(embedding, ?),"
                + " similarity_dot_product(embedding, embedding) from vector_documents");
  }

  @Test
  void insertBindsFloatArraysAsCqlVectors() {
    var statement =
        new CassandraInsertClause<>(null, document)
            .populate(new VectorDocument(1, "x-axis", new float[] {1, 0, 0}))
            .toStatement();

    assertThat(statement.getPositionalValues()).contains(CqlVector.newInstance(1f, 0f, 0f));
  }

  @Test
  void distanceOperatorsAreRejected() {
    assertThatThrownBy(
            () ->
                newDocumentQuery()
                    .select(document.embedding.l2Distance(QUERY_EMBEDDING))
                    .toStatement())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageStartingWith("CQL has no L2_DISTANCE function")
        .hasMessageContaining("orderByAnnOf");
    assertThatThrownBy(
            () -> newDocumentQuery().select(document.embedding.dimensionCount()).toStatement())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageStartingWith("CQL has no DIMENSION_COUNT function");
  }

  @Test
  void annOrderingRequiresLimit() {
    assertThatThrownBy(
            () ->
                newDocumentQuery().orderByAnnOf(document.embedding, QUERY_EMBEDDING).toStatement())
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("CQL requires a limit with ANN ordering, call limit() first");
  }

  @Test
  void annOrderingRejectsOtherOrderingAndGrouping() {
    assertThatThrownBy(
            () ->
                newDocumentQuery()
                    .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
                    .orderBy(document.title.asc())
                    .limit(1)
                    .toStatement())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageStartingWith("CQL cannot combine ANN ordering with orderBy");
    assertThatThrownBy(
            () ->
                newDocumentQuery()
                    .orderByAnnOf(document.embedding, QUERY_EMBEDDING)
                    .perPartitionLimit(1)
                    .limit(1)
                    .toStatement())
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("CQL does not support groupBy or perPartitionLimit with ANN ordering");
  }
}
