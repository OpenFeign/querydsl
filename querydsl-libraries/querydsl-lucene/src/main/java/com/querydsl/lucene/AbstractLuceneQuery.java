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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.Sort;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for queries over an {@link IndexSearcher}.
 *
 * <p>Results are ordered by relevance unless an order is given. Joins, grouping, aggregation and
 * subqueries have no Lucene equivalent and are not offered.
 *
 * <p>The top {@code offset + limit} hits are collected in memory before results are returned;
 * without a limit that is up to one entry per document in the index.
 *
 * @param <T> result type
 * @param <Q> concrete subtype
 */
public abstract class AbstractLuceneQuery<T, Q extends AbstractLuceneQuery<T, Q>>
    implements FilteredClause<Q>, Fetchable<T> {

  private static final String NON_WHITESPACE_CONTROL_CHARACTERS = "[\\p{Cntrl}&&[^\r\n\t]]";

  private final QueryMixin<Q> queryMixin;

  private final IndexSearcher searcher;

  private final LuceneSerializer serializer;

  private final Function<Document, T> transformer;

  private final List<Query> filters = new ArrayList<>();

  @Nullable private Set<String> fieldsToLoad;

  @Nullable private Sort luceneSort;

  private boolean zeroLimit;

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

  public Q where(Predicate predicate) {
    return queryMixin.where(predicate);
  }

  @Override
  public Q where(Predicate... predicates) {
    return queryMixin.where(predicates);
  }

  /** Adds a non-scoring Lucene query that every result must match */
  public Q filter(Query filter) {
    filters.add(filter);
    return queryMixin.getSelf();
  }

  /** A limit of 0 returns no results */
  public Q limit(long limit) {
    zeroLimit = limit == 0;
    return zeroLimit ? queryMixin.getSelf() : queryMixin.limit(limit);
  }

  public Q offset(long offset) {
    return queryMixin.offset(offset);
  }

  public Q restrict(QueryModifiers modifiers) {
    zeroLimit = false;
    return queryMixin.restrict(modifiers);
  }

  public Q orderBy(OrderSpecifier<?> orderSpecifier) {
    return queryMixin.orderBy(orderSpecifier);
  }

  public Q orderBy(OrderSpecifier<?>... orderSpecifiers) {
    return queryMixin.orderBy(orderSpecifiers);
  }

  /** Orders by the given Lucene sort instead of the {@link OrderSpecifier}s */
  public Q orderBy(Sort sort) {
    this.luceneSort = sort;
    return queryMixin.getSelf();
  }

  public <P> Q set(ParamExpression<P> param, P value) {
    return queryMixin.set(param, value);
  }

  /** Loads only the given stored fields */
  public Q loadOnlyFields(Set<String> fieldsToLoad) {
    this.fieldsToLoad = fieldsToLoad;
    return queryMixin.getSelf();
  }

  public Q loadOnlyFields(Path<?>... paths) {
    Set<String> fields = new HashSet<>();
    for (Path<?> path : paths) {
      fields.add(serializer.toField(path));
    }
    return loadOnlyFields(fields);
  }

  /** The Lucene query this Querydsl query executes, filters included */
  public Query asQuery() {
    var metadata = queryMixin.getMetadata();
    var where = metadata.getWhere();
    Query searchQuery =
        where == null ? MatchAllDocsQuery.INSTANCE : serializer.toQuery(where, metadata);
    if (filters.isEmpty()) {
      return searchQuery;
    }
    if (searchQuery instanceof KnnFloatVectorQuery knnQuery) {
      var knnFilterBuilder = new BooleanQuery.Builder();
      if (knnQuery.getFilter() != null) {
        knnFilterBuilder.add(knnQuery.getFilter(), Occur.FILTER);
      }
      filters.forEach(filter -> knnFilterBuilder.add(filter, Occur.FILTER));
      return new KnnFloatVectorQuery(
          knnQuery.getField(),
          knnQuery.getTargetCopy(),
          knnQuery.getK(),
          knnFilterBuilder.build(),
          knnQuery.getSearchStrategy());
    }
    var booleanQueryBuilder = new BooleanQuery.Builder().add(searchQuery, Occur.MUST);
    filters.forEach(filter -> booleanQueryBuilder.add(filter, Occur.FILTER));
    return booleanQueryBuilder.build();
  }

  @Override
  public List<T> fetch() {
    return CloseableIterator.asList(search(Long.MAX_VALUE));
  }

  @Override
  public CloseableIterator<T> iterate() {
    return search(Long.MAX_VALUE);
  }

  @Nullable
  @Override
  public T fetchFirst() {
    var resultIterator = search(1);
    return resultIterator.hasNext() ? resultIterator.next() : null;
  }

  @Nullable
  @Override
  public T fetchOne() throws NonUniqueResultException {
    var resultIterator = search(2);
    if (!resultIterator.hasNext()) {
      return null;
    }
    var onlyResult = resultIterator.next();
    if (resultIterator.hasNext()) {
      throw new NonUniqueResultException();
    }
    return onlyResult;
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

  private CloseableIterator<T> search(long maxResults) {
    var modifiers = queryMixin.getMetadata().getModifiers();
    long offset = modifiers.getOffset() != null ? modifiers.getOffset() : 0;
    long limit =
        modifiers.getLimit() != null ? Math.min(modifiers.getLimit(), maxResults) : maxResults;
    try {
      int maxDoc = searcher.getIndexReader().maxDoc();
      if (zeroLimit || offset >= maxDoc) {
        return CloseableIterator.of(Collections.emptyIterator());
      }
      var numHits = (int) (offset + Math.min(limit, maxDoc - offset));
      var sort = luceneSort != null ? luceneSort : toSort();
      var topDocs =
          sort == null
              ? searcher.search(asQuery(), numHits)
              : searcher.search(asQuery(), numHits, sort);
      var storedFields = searcher.storedFields();
      return CloseableIterator.of(
          Arrays.stream(topDocs.scoreDocs)
              .skip(offset)
              .map(hit -> load(storedFields, hit.doc))
              .iterator());
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  private T load(StoredFields storedFields, int docId) {
    try {
      return transformer.apply(
          fieldsToLoad == null
              ? storedFields.document(docId)
              : storedFields.document(docId, fieldsToLoad));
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
    return asQuery().toString().replaceAll(NON_WHITESPACE_CONTROL_CHARACTERS, "_");
  }
}
