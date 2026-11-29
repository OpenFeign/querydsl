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

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.QueryException;
import com.querydsl.core.dml.DeleteClause;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.Predicate;
import java.io.IOException;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;

/**
 * Deletes the documents matching a predicate through {@link IndexWriter#deleteDocuments(Query...)};
 * without a predicate every document is deleted. Nothing is committed: call {@link
 * IndexWriter#commit()} for durability and reopen searchers to see the change.
 */
public class LuceneDeleteClause implements DeleteClause<LuceneDeleteClause> {

  private final IndexWriter writer;

  private final LuceneSerializer serializer;

  private final DefaultQueryMetadata metadata = new DefaultQueryMetadata();

  private boolean countAffected;

  public LuceneDeleteClause(IndexWriter writer) {
    this(writer, LuceneSerializer.DEFAULT);
  }

  public LuceneDeleteClause(IndexWriter writer, LuceneSerializer serializer) {
    this.writer = writer;
    this.serializer = serializer;
  }

  @Override
  public LuceneDeleteClause where(Predicate... o) {
    for (Predicate predicate : o) {
      metadata.addWhere(predicate);
    }
    return this;
  }

  public <P> LuceneDeleteClause set(ParamExpression<P> param, P value) {
    metadata.setParam(param, value);
    return this;
  }

  public Query asQuery() {
    var where = metadata.getWhere();
    return where == null ? MatchAllDocsQuery.INSTANCE : serializer.toQuery(where, metadata);
  }

  /**
   * Makes {@link #execute()} count the matching documents on a near real-time reader before
   * deleting. Opening that reader flushes pending changes into a new segment, and the count can be
   * off when other threads write concurrently.
   */
  public LuceneDeleteClause countAffected() {
    this.countAffected = true;
    return this;
  }

  /**
   * @return the number of matching documents when {@link #countAffected()} was called, otherwise -1
   *     (unknown)
   */
  @Override
  public long execute() {
    var query = asQuery();
    try {
      var deleted = countAffected ? count(writer, query) : -1;
      writer.deleteDocuments(query);
      return deleted;
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  static long count(IndexWriter writer, Query query) throws IOException {
    try (var reader = DirectoryReader.open(writer)) {
      return new IndexSearcher(reader).count(query);
    }
  }

  @Override
  public String toString() {
    return asQuery().toString();
  }
}
