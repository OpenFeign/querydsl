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

import com.querydsl.core.CloseableIterator;
import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.Fetchable;
import com.querydsl.core.FilteredClause;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.QueryException;
import com.querydsl.core.QueryModifiers;
import com.querydsl.core.QueryResults;
import com.querydsl.core.support.QueryMixin;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.apache.lucene.document.Document;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.Sort;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for queries over an {@link IndexSearcher}.
 *
 * <p>Results are ordered by relevance unless {@link #orderBy} or {@link #sort} is given. Joins,
 * grouping, aggregation and subqueries have no Lucene equivalent and are not offered.
 *
 * <p>The top {@code offset + limit} hits are collected in memory before results are returned;
 * without a limit that is up to one entry per document in the index.
 *
 * @param <T> result type
 * @param <Q> concrete subtype
 */
public abstract class AbstractLuceneQuery<T, Q extends AbstractLuceneQuery<T, Q>>
    implements FilteredClause<Q>, Fetchable<T> {

  private static final String JAVA_ISO_CONTROL = "[\\p{Cntrl}&&[^\r\n\t]]";

  private final QueryMixin<Q> queryMixin;

  private final IndexSearcher searcher;

  private final LuceneSerializer serializer;

  private final Function<Document, T> transformer;

  private final List<Query> filters = new ArrayList<>();

  @Nullable private Set<String> fieldsToLoad;

  @Nullable private Sort sort;

  @SuppressWarnings("unchecked")
  public AbstractLuceneQuery(
      LuceneSerializer serializer, IndexSearcher searcher, Function<Document, T> transformer) {
    this.queryMixin = new QueryMixin<>((Q) this, new DefaultQueryMetadata());
    this.serializer = serializer;
    this.searcher = searcher;
    this.transformer = transformer;
  }

  public AbstractLuceneQuery(IndexSearcher searcher, Function<Document, T> transformer) {
    this(LuceneSerializer.DEFAULT, searcher, transformer);
  }

  public Q where(Predicate e) {
    return queryMixin.where(e);
  }

  @Override
  public Q where(Predicate... e) {
    return queryMixin.where(e);
  }

  /** Adds a non-scoring Lucene query that every result must match */
  @SuppressWarnings("unchecked")
  public Q filter(Query filter) {
    filters.add(filter);
    return (Q) this;
  }

  public Q limit(long limit) {
    return queryMixin.limit(limit);
  }

  public Q offset(long offset) {
    return queryMixin.offset(offset);
  }

  public Q restrict(QueryModifiers modifiers) {
    return queryMixin.restrict(modifiers);
  }

  public Q orderBy(OrderSpecifier<?> o) {
    return queryMixin.orderBy(o);
  }

  public Q orderBy(OrderSpecifier<?>... o) {
    return queryMixin.orderBy(o);
  }

  /** Uses the given Lucene sort instead of the {@link #orderBy} clauses */
  @SuppressWarnings("unchecked")
  public Q sort(Sort sort) {
    this.sort = sort;
    return (Q) this;
  }

  public <P> Q set(ParamExpression<P> param, P value) {
    return queryMixin.set(param, value);
  }

  /** Loads only the given stored fields */
  @SuppressWarnings("unchecked")
  public Q load(Set<String> fieldsToLoad) {
    this.fieldsToLoad = fieldsToLoad;
    return (Q) this;
  }

  public Q load(Path<?>... paths) {
    Set<String> fields = new HashSet<>();
    for (Path<?> path : paths) {
      fields.add(serializer.toField(path));
    }
    return load(fields);
  }

  /** The Lucene query this Querydsl query executes, filters included */
  public Query asQuery() {
    var metadata = queryMixin.getMetadata();
    var where = metadata.getWhere();
    Query query = where == null ? MatchAllDocsQuery.INSTANCE : serializer.toQuery(where, metadata);
    if (filters.isEmpty()) {
      return query;
    }
    var builder = new BooleanQuery.Builder().add(query, Occur.MUST);
    filters.forEach(filter -> builder.add(filter, Occur.FILTER));
    return builder.build();
  }

  @Override
  public List<T> fetch() {
    List<T> results = new ArrayList<>();
    search(Long.MAX_VALUE).forEachRemaining(results::add);
    return results;
  }

  @Override
  public CloseableIterator<T> iterate() {
    return search(Long.MAX_VALUE);
  }

  @Nullable
  @Override
  public T fetchFirst() {
    var results = search(1);
    return results.hasNext() ? results.next() : null;
  }

  @Nullable
  @Override
  public T fetchOne() throws NonUniqueResultException {
    var results = search(2);
    if (!results.hasNext()) {
      return null;
    }
    var result = results.next();
    if (results.hasNext()) {
      throw new NonUniqueResultException();
    }
    return result;
  }

  @Override
  public QueryResults<T> fetchResults() {
    return new QueryResults<>(fetch(), queryMixin.getMetadata().getModifiers(), fetchCount());
  }

  @Override
  public long fetchCount() {
    try {
      return searcher.count(asQuery());
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  private ResultIterator<T> search(long maxResults) {
    var modifiers = queryMixin.getMetadata().getModifiers();
    long offset = modifiers.getOffset() != null ? modifiers.getOffset() : 0;
    long limit =
        modifiers.getLimit() != null ? Math.min(modifiers.getLimit(), maxResults) : maxResults;
    try {
      var storedFields = searcher.storedFields();
      int maxDoc = searcher.getIndexReader().maxDoc();
      if (offset >= maxDoc) {
        return new ResultIterator<>(new ScoreDoc[0], 0, storedFields, fieldsToLoad, transformer);
      }
      var numHits = (int) (offset + Math.min(limit, maxDoc - offset));
      var luceneSort = sort != null ? sort : toSort();
      var topDocs =
          luceneSort == null
              ? searcher.search(asQuery(), numHits)
              : searcher.search(asQuery(), numHits, luceneSort);
      return new ResultIterator<>(
          topDocs.scoreDocs, (int) offset, storedFields, fieldsToLoad, transformer);
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  @Nullable
  private Sort toSort() {
    var orderBy = queryMixin.getMetadata().getOrderBy();
    return orderBy.isEmpty() ? null : serializer.toSort(orderBy);
  }

  @Override
  public String toString() {
    return asQuery().toString().replaceAll(JAVA_ISO_CONTROL, "_");
  }
}
