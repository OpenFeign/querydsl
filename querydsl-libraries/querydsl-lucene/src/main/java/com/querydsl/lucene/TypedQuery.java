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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.Path;
import java.util.function.Function;
import org.apache.lucene.document.Document;
import org.apache.lucene.search.IndexSearcher;

/**
 * Query returning results transformed from Lucene {@link Document}s.
 *
 * @param <T> result type
 */
public class TypedQuery<T> extends AbstractLuceneQuery<T, TypedQuery<T>> {

  public TypedQuery(IndexSearcher searcher, Function<Document, T> transformer) {
    super(searcher, transformer);
  }

  public TypedQuery(
      LuceneSerializer serializer, IndexSearcher searcher, Function<Document, T> transformer) {
    super(serializer, searcher, transformer);
  }

  /** Projects stored fields, e.g. {@code Projections.bean(Person.class, person.name)} */
  public TypedQuery(IndexSearcher searcher, FactoryExpression<T> projection) {
    this(LuceneSerializer.DEFAULT, searcher, projection);
  }

  public TypedQuery(
      LuceneSerializer serializer, IndexSearcher searcher, FactoryExpression<T> projection) {
    super(serializer, searcher, new DocumentProjection<>(serializer, projection));
    load(projection.getArgs().stream().map(TypedQuery::path).toArray(Path<?>[]::new));
  }

  private static Path<?> path(Expression<?> arg) {
    if (arg instanceof Path<?> path) {
      return path;
    }
    throw new UnsupportedOperationException(
        "Lucene projections can only read stored fields, not " + arg);
  }
}
