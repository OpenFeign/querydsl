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
 * Adds documents through an {@link IndexWriter}. Nothing is committed: call {@link
 * IndexWriter#commit()} for durability and reopen searchers (e.g. {@code SearcherManager}) to see
 * the new documents.
 */
public class LuceneInsertClause implements DMLClause<LuceneInsertClause> {

  private final IndexWriter writer;

  private final DocumentBuilder document;

  private final List<Document> batch = new ArrayList<>();

  public LuceneInsertClause(IndexWriter writer) {
    this(writer, LuceneSerializer.DEFAULT, new DefaultFieldMapper());
  }

  public LuceneInsertClause(
      IndexWriter writer, LuceneSerializer serializer, LuceneFieldMapper mapper) {
    this.writer = writer;
    this.document = new DocumentBuilder(serializer, mapper);
  }

  public <T> LuceneInsertClause set(Path<T> path, @Nullable T value) {
    document.set(path, value);
    return this;
  }

  /** Sets every property of {@code bean} that has a path in {@code entity} */
  public <T> LuceneInsertClause populate(EntityPath<T> entity, T bean) {
    document.populate(entity, bean);
    return this;
  }

  /** Adds a field as is, for index options the field mapper does not cover */
  public LuceneInsertClause add(IndexableField field) {
    document.add(field);
    return this;
  }

  /** Finishes the current document and starts the next one */
  public LuceneInsertClause addBatch() {
    batch.add(document.build());
    return this;
  }

  public boolean isEmpty() {
    return batch.isEmpty() && document.isEmpty();
  }

  /**
   * @return the number of documents added
   */
  @Override
  public long execute() {
    if (!document.isEmpty()) {
      addBatch();
    }
    try {
      writer.addDocuments(batch);
      return batch.size();
    } catch (IOException e) {
      throw new QueryException(e);
    } finally {
      batch.clear();
    }
  }

  @Override
  public String toString() {
    return batch.isEmpty() ? document.peek().toString() : batch.toString();
  }
}
