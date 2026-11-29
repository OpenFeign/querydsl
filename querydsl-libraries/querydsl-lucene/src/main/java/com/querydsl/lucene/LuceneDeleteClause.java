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
import java.util.function.Supplier;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.QueryVisitor;
import org.apache.lucene.util.automaton.ByteRunAutomaton;

/**
 * Deletes the documents matching a predicate through {@link IndexWriter#deleteDocuments(Query...)};
 * without a predicate every document is deleted. Nothing is committed: call {@link
 * IndexWriter#commit()} for durability and reopen searchers to see the change.
 */
public class LuceneDeleteClause implements DeleteClause<LuceneDeleteClause> {

  private final IndexWriter writer;

  private final LuceneSerializer serializer;

  private final DefaultQueryMetadata metadata = new DefaultQueryMetadata();

  private boolean affectedCountEnabled;

  public LuceneDeleteClause(IndexWriter writer) {
    this(writer, LuceneSerializer.DEFAULT);
  }

  public LuceneDeleteClause(IndexWriter writer, LuceneSerializer serializer) {
    this.writer = writer;
    this.serializer = serializer;
  }

  @Override
  public LuceneDeleteClause where(Predicate... predicates) {
    for (Predicate predicate : predicates) {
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
  public LuceneDeleteClause enableAffectedCount() {
    this.affectedCountEnabled = true;
    return this;
  }

  /**
   * @return the number of matching documents when {@link #enableAffectedCount()} was called,
   *     otherwise -1 (unknown)
   */
  @Override
  public long execute() {
    var query = asQuery();
    checkClauseCount(query);
    try {
      var deletedCount = affectedCountEnabled ? countMatchingDocuments(writer, query) : -1;
      writer.deleteDocuments(query);
      return deletedCount;
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  static long countMatchingDocuments(IndexWriter writer, Query query) throws IOException {
    try (var reader = DirectoryReader.open(writer)) {
      return new IndexSearcher(reader).count(query);
    }
  }

  /**
   * IndexWriter applies buffered deletes later and closes itself when one fails, so a query
   * IndexSearcher would reject is rejected here, in the caller's thread.
   */
  private static void checkClauseCount(Query query) {
    var maxClauseCount = IndexSearcher.getMaxClauseCount();
    query.visit(
        new QueryVisitor() {
          private int clauseCount;

          private void countClause() {
            if (++clauseCount > maxClauseCount) {
              throw new QueryException(
                  "Delete query has more than " + maxClauseCount + " clauses: " + query);
            }
          }

          @Override
          public QueryVisitor getSubVisitor(Occur occur, Query parent) {
            return this;
          }

          @Override
          public void visitLeaf(Query leaf) {
            countClause();
          }

          @Override
          public void consumeTerms(Query leaf, Term... terms) {
            countClause();
          }

          @Override
          public void consumeTermsMatching(
              Query leaf, String field, Supplier<ByteRunAutomaton> automaton) {
            countClause();
          }
        });
  }

  @Override
  public String toString() {
    return asQuery().toString();
  }
}
