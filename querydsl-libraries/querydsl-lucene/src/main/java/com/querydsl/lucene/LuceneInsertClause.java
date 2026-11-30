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

import com.querydsl.core.QueryException;
import com.querydsl.core.dml.DMLClause;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Path;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexableField;
import org.jetbrains.annotations.Nullable;

/**
 * Adds documents through an {@link IndexWriter}. Use the serializer that queries the index, so
 * keyword paths (such as update keys) are indexed as untokenized terms. Nothing is committed: call
 * {@link IndexWriter#commit()} for durability and reopen searchers (e.g. {@code SearcherManager})
 * to see the new documents.
 */
public class LuceneInsertClause implements DMLClause<LuceneInsertClause> {

  private final IndexWriter writer;

  private final DocumentBuilder documentBuilder;

  private final List<Document> pendingDocuments = new ArrayList<>();

  public LuceneInsertClause(IndexWriter writer, LuceneSerializer serializer) {
    this(writer, serializer, new DefaultFieldMapper(serializer));
  }

  public LuceneInsertClause(
      IndexWriter writer, LuceneSerializer serializer, LuceneFieldMapper mapper) {
    this.writer = writer;
    this.documentBuilder = new DocumentBuilder(serializer, mapper);
  }

  public <T> LuceneInsertClause set(Path<T> path, @Nullable T value) {
    documentBuilder.set(path, value);
    return this;
  }

  /** Sets every property of {@code bean} that has a path in {@code entity} */
  public <T> LuceneInsertClause populate(EntityPath<T> entity, T bean) {
    documentBuilder.populate(entity, bean);
    return this;
  }

  /** Adds a field as is, for index options the field mapper does not cover */
  public LuceneInsertClause addField(IndexableField field) {
    documentBuilder.addField(field);
    return this;
  }

  /** Finishes the current document and starts the next one */
  public LuceneInsertClause addBatch() {
    pendingDocuments.add(documentBuilder.buildAndReset());
    return this;
  }

  public boolean isEmpty() {
    return pendingDocuments.isEmpty() && documentBuilder.isEmpty();
  }

  /**
   * @return the number of documents added
   */
  @Override
  public long execute() {
    if (!documentBuilder.isEmpty()) {
      addBatch();
    }
    try {
      writer.addDocuments(pendingDocuments);
      return pendingDocuments.size();
    } catch (IOException e) {
      throw new QueryException(e);
    } finally {
      pendingDocuments.clear();
    }
  }

  @Override
  public String toString() {
    return pendingDocuments.isEmpty()
        ? documentBuilder.peek().toString()
        : pendingDocuments.toString();
  }
}
