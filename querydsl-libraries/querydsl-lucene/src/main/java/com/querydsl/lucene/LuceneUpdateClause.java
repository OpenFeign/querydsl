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
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.TermQuery;
import org.jetbrains.annotations.Nullable;

/**
 * Replaces the documents whose {@code key} field equals the key value with one new document,
 * through {@link IndexWriter#updateDocument}. Lucene cannot modify a document in place, so the new
 * document is built only from what is set here; fields that are not set are gone after the update.
 * The key must be a keyword path of the serializer, so inserts made with that serializer index it
 * as the untokenized term the update matches.
 *
 * <p>Nothing is committed: call {@link IndexWriter#commit()} for durability and reopen searchers to
 * see the change.
 */
public class LuceneUpdateClause implements DMLClause<LuceneUpdateClause> {

  private final IndexWriter writer;

  private final DocumentBuilder documentBuilder;

  private final Term keyTerm;

  private boolean affectedCountEnabled;

  public LuceneUpdateClause(
      IndexWriter writer, LuceneSerializer serializer, Path<String> key, String keyValue) {
    this(writer, serializer, new DefaultFieldMapper(serializer), key, keyValue);
  }

  public LuceneUpdateClause(
      IndexWriter writer,
      LuceneSerializer serializer,
      LuceneFieldMapper mapper,
      Path<String> key,
      String keyValue) {
    if (!serializer.isKeyword(key)) {
      throw new IllegalArgumentException(
          key + " must be a keyword path of the serializer to be used as an update key");
    }
    this.writer = writer;
    this.documentBuilder = new DocumentBuilder(serializer, mapper);
    this.keyTerm = new Term(documentBuilder.toFieldName(key), keyValue);
  }

  public <T> LuceneUpdateClause set(Path<T> path, @Nullable T value) {
    documentBuilder.set(path, value);
    return this;
  }

  /** Sets every property of {@code bean} that has a path in {@code entity} */
  public <T> LuceneUpdateClause populate(EntityPath<T> entity, T bean) {
    documentBuilder.populate(entity, bean);
    return this;
  }

  /** Adds a field as is, for index options the field mapper does not cover */
  public LuceneUpdateClause addField(IndexableField field) {
    documentBuilder.addField(field);
    return this;
  }

  /**
   * Makes {@link #execute()} count the documents holding the key on a near real-time reader before
   * replacing them. Opening that reader flushes pending changes into a new segment, and the count
   * can be off when other threads write concurrently.
   */
  public LuceneUpdateClause enableAffectedCount() {
    this.affectedCountEnabled = true;
    return this;
  }

  /**
   * @return when {@link #enableAffectedCount()} was called, the number of documents replaced (0
   *     when the key was absent and the document was added), otherwise -1 (unknown)
   */
  @Override
  public long execute() {
    for (var existingKeyValue : documentBuilder.peek().getValues(keyTerm.field())) {
      if (!existingKeyValue.equals(keyTerm.text())) {
        throw new IllegalArgumentException(
            "Key field "
                + keyTerm.field()
                + " is "
                + keyTerm.text()
                + ", it cannot be changed to "
                + existingKeyValue);
      }
    }
    var replacement = documentBuilder.buildAndReset();
    replacement.removeFields(keyTerm.field());
    DefaultFieldMapper.keyword(keyTerm.field(), keyTerm.text(), true).forEach(replacement::add);
    try {
      var affectedCount =
          affectedCountEnabled
              ? LuceneDeleteClause.countMatchingDocuments(writer, new TermQuery(keyTerm))
              : -1;
      writer.updateDocument(keyTerm, replacement);
      return affectedCount;
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  @Override
  public String toString() {
    return keyTerm + " " + documentBuilder.peek();
  }
}
