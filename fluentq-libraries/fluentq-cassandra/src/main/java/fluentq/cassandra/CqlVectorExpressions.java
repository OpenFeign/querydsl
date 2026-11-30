/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.cassandra;

import fluentq.core.types.ConstantImpl;
import fluentq.core.types.Expression;
import fluentq.core.types.dsl.Expressions;
import fluentq.core.types.dsl.NumberExpression;

/**
 * Cassandra 5 similarity scores between 0 and 1, where 1 is most similar. CQL only accepts them in
 * the select clause; {@link CassandraQuery#orderByAnnOf} finds the nearest vectors.
 */
public final class CqlVectorExpressions {

  private CqlVectorExpressions() {}

  /** {@code similarity_cosine}, which is {@code (1 + cosine similarity) / 2} */
  public static NumberExpression<Float> similarityCosine(
      Expression<float[]> vector, Expression<float[]> other) {
    return similarity(CqlVectorOps.SIMILARITY_COSINE, vector, other);
  }

  public static NumberExpression<Float> similarityCosine(
      Expression<float[]> vector, float[] other) {
    return similarityCosine(vector, ConstantImpl.create(other));
  }

  /** {@code similarity_euclidean}, which is {@code 1 / (1 + squared Euclidean distance)} */
  public static NumberExpression<Float> similarityEuclidean(
      Expression<float[]> vector, Expression<float[]> other) {
    return similarity(CqlVectorOps.SIMILARITY_EUCLIDEAN, vector, other);
  }

  public static NumberExpression<Float> similarityEuclidean(
      Expression<float[]> vector, float[] other) {
    return similarityEuclidean(vector, ConstantImpl.create(other));
  }

  /** {@code similarity_dot_product}, which is {@code (1 + dot product) / 2} */
  public static NumberExpression<Float> similarityDotProduct(
      Expression<float[]> vector, Expression<float[]> other) {
    return similarity(CqlVectorOps.SIMILARITY_DOT_PRODUCT, vector, other);
  }

  public static NumberExpression<Float> similarityDotProduct(
      Expression<float[]> vector, float[] other) {
    return similarityDotProduct(vector, ConstantImpl.create(other));
  }

  private static NumberExpression<Float> similarity(
      CqlVectorOps operator, Expression<float[]> vector, Expression<float[]> other) {
    return Expressions.numberOperation(Float.class, operator, vector, other);
  }
}
