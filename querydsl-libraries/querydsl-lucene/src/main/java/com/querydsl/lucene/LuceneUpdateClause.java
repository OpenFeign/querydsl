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
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.util.BytesRef;
import org.jetbrains.annotations.Nullable;

/**
 * Replaces the documents whose keyword {@code key} field equals the key value with one new
 * document, through {@link IndexWriter#updateDocument}. Lucene cannot modify a document in place,
 * so the new document is built only from what is set here; fields that are not set are gone after
 * the update. The key field is always written as an untokenized {@code StringField}, so index the
 * key the same way when inserting (e.g. {@code new DefaultFieldMapper(person.id)}).
 *
 * <p>Nothing is committed: call {@link IndexWriter#commit()} for durability and reopen searchers to
 * see the change.
 */
public class LuceneUpdateClause implements DMLClause<LuceneUpdateClause> {

  private final IndexWriter writer;

  private final DocumentBuilder document;

  private final Term key;

  private boolean countAffected;

  public LuceneUpdateClause(IndexWriter writer, Path<String> key, String value) {
    this(writer, LuceneSerializer.DEFAULT, new DefaultFieldMapper(key), key, value);
  }

  public LuceneUpdateClause(
      IndexWriter writer,
      LuceneSerializer serializer,
      LuceneFieldMapper mapper,
      Path<String> key,
      String value) {
    this.writer = writer;
    this.document = new DocumentBuilder(serializer, mapper);
    this.key = new Term(document.toField(key), value);
  }

  public <T> LuceneUpdateClause set(Path<T> path, @Nullable T value) {
    document.set(path, value);
    return this;
  }

  /** Sets every property of {@code bean} that has a path in {@code entity} */
  public <T> LuceneUpdateClause populate(EntityPath<T> entity, T bean) {
    document.populate(entity, bean);
    return this;
  }

  /** Adds a field as is, for index options the field mapper does not cover */
  public LuceneUpdateClause add(IndexableField field) {
    document.add(field);
    return this;
  }

  /**
   * Makes {@link #execute()} count the documents holding the key on a near real-time reader before
   * replacing them. Opening that reader flushes pending changes into a new segment, and the count
   * can be off when other threads write concurrently.
   */
  public LuceneUpdateClause countAffected() {
    this.countAffected = true;
    return this;
  }

  /**
   * @return when {@link #countAffected()} was called, the number of documents replaced (0 when the
   *     key was absent and the document was added), otherwise -1 (unknown)
   */
  @Override
  public long execute() {
    var doc = document.build();
    for (var value : doc.getValues(key.field())) {
      if (!value.equals(key.text())) {
        throw new IllegalArgumentException(
            "Key field "
                + key.field()
                + " is "
                + key.text()
                + ", it cannot be changed to "
                + value);
      }
    }
    doc.removeFields(key.field());
    doc.add(new StringField(key.field(), key.text(), Store.YES));
    doc.add(new SortedDocValuesField(key.field(), new BytesRef(key.text())));
    try {
      var replaced = countAffected ? LuceneDeleteClause.count(writer, new TermQuery(key)) : -1;
      writer.updateDocument(key, doc);
      return replaced;
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  @Override
  public String toString() {
    return key + " " + document.peek();
  }
}
