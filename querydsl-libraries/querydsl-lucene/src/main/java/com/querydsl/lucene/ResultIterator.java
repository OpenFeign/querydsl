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
import com.querydsl.core.QueryException;
import java.io.IOException;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Function;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.StoredFields;
import org.apache.lucene.search.ScoreDoc;
import org.jetbrains.annotations.Nullable;

final class ResultIterator<T> implements CloseableIterator<T> {

  private final ScoreDoc[] scoreDocs;

  private final StoredFields storedFields;

  @Nullable private final Set<String> fieldsToLoad;

  private final Function<Document, T> transformer;

  private int cursor;

  ResultIterator(
      ScoreDoc[] scoreDocs,
      int offset,
      StoredFields storedFields,
      @Nullable Set<String> fieldsToLoad,
      Function<Document, T> transformer) {
    this.scoreDocs = scoreDocs;
    this.cursor = offset;
    this.storedFields = storedFields;
    this.fieldsToLoad = fieldsToLoad;
    this.transformer = transformer;
  }

  @Override
  public boolean hasNext() {
    return cursor < scoreDocs.length;
  }

  @Override
  public T next() {
    if (!hasNext()) {
      throw new NoSuchElementException();
    }
    var doc = scoreDocs[cursor++].doc;
    try {
      var document =
          fieldsToLoad == null
              ? storedFields.document(doc)
              : storedFields.document(doc, fieldsToLoad);
      return transformer.apply(document);
    } catch (IOException e) {
      throw new QueryException(e);
    }
  }

  @Override
  public void close() {}
}
