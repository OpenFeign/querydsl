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

import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.FuzzyQuery;
import org.apache.lucene.search.Query;

/** Lucene specific predicates */
public final class LuceneExpressions {

  public static BooleanExpression fuzzyLike(Path<String> path, String termText) {
    return wrapQuery(new FuzzyQuery(createTerm(path, termText)));
  }

  public static BooleanExpression fuzzyLike(Path<String> path, String termText, int maxEdits) {
    return wrapQuery(new FuzzyQuery(createTerm(path, termText), maxEdits));
  }

  public static BooleanExpression fuzzyLike(
      Path<String> path, String termText, int maxEdits, int prefixLength) {
    return wrapQuery(new FuzzyQuery(createTerm(path, termText), maxEdits, prefixLength));
  }

  /**
   * The {@code k} documents nearest to {@code target}, ranked by the similarity function the vector
   * field was indexed with. Predicates and-ed with it narrow the candidates before the search.
   */
  public static BooleanExpression knn(Path<float[]> path, float[] target, int k) {
    return knn(path, ConstantImpl.create(target), k);
  }

  public static BooleanExpression knn(Path<float[]> path, Expression<float[]> target, int k) {
    return Expressions.booleanOperation(LuceneOps.KNN, path, target, ConstantImpl.create(k));
  }

  public static BooleanExpression wrapQuery(Query luceneQuery) {
    return new NativeQueryElement(luceneQuery);
  }

  private static Term createTerm(Path<String> path, String termText) {
    return new Term(LuceneSerializer.DEFAULT.toField(path), termText);
  }

  private LuceneExpressions() {}
}
