/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.querydsl.lucene;

import static com.querydsl.lucene.LuceneExpressions.knn;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.Param;
import java.util.List;
import org.apache.lucene.analysis.standard.StandardAnalyzer;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.Term;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.ByteBuffersDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LuceneVectorTest {

  private static final float[] X_AXIS = {1, 0, 0};

  private final QArticle article = QArticle.article;

  private final LuceneSerializer serializer =
      new LuceneSerializer(false, true, article.title, article.category);

  private IndexWriter writer;

  @AfterEach
  void closeWriter() throws Exception {
    writer.close();
  }

  private IndexSearcher indexArticles(VectorSimilarityFunction similarity) throws Exception {
    writer =
        new IndexWriter(new ByteBuffersDirectory(), new IndexWriterConfig(new StandardAnalyzer()));
    var insert =
        new LuceneInsertClause(writer, serializer, new DefaultFieldMapper(serializer, similarity));
    for (var sample :
        List.of(
            new Article("x-axis", "a", 1, 0, 0),
            new Article("y-axis", "b", 0, 1, 0),
            new Article("near x-axis", "b", 0.9f, 0.1f, 0),
            new Article("diagonal", "a", 2, 2, 2))) {
      insert.populate(article, sample).addBatch();
    }
    insert.execute();
    writer.commit();
    return new IndexSearcher(DirectoryReader.open(writer));
  }

  private IndexSearcher indexArticles() throws Exception {
    return indexArticles(VectorSimilarityFunction.EUCLIDEAN);
  }

  private TypedQuery<String> titleQuery(IndexSearcher searcher) {
    return new TypedQuery<>(serializer, searcher, document -> document.get("title"));
  }

  @Test
  void knn_returns_the_nearest_documents_first() throws Exception {
    assertThat(titleQuery(indexArticles()).where(knn(article.embedding, X_AXIS, 2)).fetch())
        .containsExactly("x-axis", "near x-axis");
  }

  @Test
  void knn_ranks_by_the_similarity_function_of_the_field() throws Exception {
    float[] ones = {1, 1, 1};
    assertThat(titleQuery(indexArticles()).where(knn(article.embedding, ones, 1)).fetch())
        .containsExactly("near x-axis");
    writer.close();
    assertThat(
            titleQuery(indexArticles(VectorSimilarityFunction.COSINE))
                .where(knn(article.embedding, ones, 1))
                .fetch())
        .containsExactly("diagonal");
  }

  @Test
  void predicates_and_ed_with_knn_filter_the_candidates_before_the_search() throws Exception {
    var searcher = indexArticles();
    var query =
        titleQuery(searcher).where(knn(article.embedding, X_AXIS, 1), article.category.eq("b"));

    assertThat(query.asQuery()).isInstanceOf(KnnFloatVectorQuery.class);
    assertThat(query.fetch()).containsExactly("near x-axis");
  }

  @Test
  void lucene_filters_narrow_the_knn_candidates() throws Exception {
    var searcher = indexArticles();
    assertThat(
            titleQuery(searcher)
                .where(knn(article.embedding, X_AXIS, 1), article.title.ne("near x-axis"))
                .filter(new TermQuery(new Term("category", "b")))
                .fetch())
        .containsExactly("y-axis");
  }

  @Test
  void knn_combines_with_other_predicates_in_boolean_queries() throws Exception {
    var searcher = indexArticles();
    assertThat(
            titleQuery(searcher)
                .where(knn(article.embedding, X_AXIS, 1).or(article.title.eq("diagonal")))
                .fetchCount())
        .isEqualTo(2);
    assertThat(titleQuery(searcher).where(knn(article.embedding, X_AXIS, 3).not()).fetch())
        .containsExactly("diagonal");
  }

  @Test
  void knn_target_can_be_a_parameter() throws Exception {
    var target = new Param<>(float[].class, "target");
    assertThat(
            titleQuery(indexArticles())
                .where(knn(article.embedding, target, 1))
                .set(target, new float[] {0, 1, 0})
                .fetchOne())
        .isEqualTo("y-axis");
  }

  @Test
  void projections_read_stored_vectors() throws Exception {
    var row =
        new TypedQuery<>(
                serializer, indexArticles(), Projections.tuple(article.title, article.embedding))
            .where(article.title.eq("near x-axis"))
            .fetchOne();

    assertThat(row.get(article.embedding)).containsExactly(0.9f, 0.1f, 0f);
  }

  @Test
  void vector_distances_are_rejected() throws Exception {
    var searcher = indexArticles();
    assertThatThrownBy(
            () -> titleQuery(searcher).where(article.embedding.l2Distance(X_AXIS).lt(1.0)).fetch())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageStartingWith("L2_DISTANCE cannot be computed by Lucene");
    assertThatThrownBy(
            () ->
                titleQuery(searcher)
                    .orderBy(article.embedding.cosineDistance(X_AXIS).asc())
                    .fetch())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageStartingWith("COSINE_DISTANCE cannot be computed by Lucene");
    assertThatThrownBy(
            () ->
                new TypedQuery<>(
                    serializer,
                    searcher,
                    Projections.tuple(article.title, article.embedding.innerProduct(X_AXIS))))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageStartingWith("INNER_PRODUCT cannot be computed by Lucene");
  }

  @Test
  void vector_fields_only_support_knn() throws Exception {
    var searcher = indexArticles();
    assertThatThrownBy(() -> titleQuery(searcher).where(article.embedding.eq(X_AXIS)).fetch())
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage(
            "Vector field article.embedding can only be searched with LuceneExpressions.knn");
  }
}
