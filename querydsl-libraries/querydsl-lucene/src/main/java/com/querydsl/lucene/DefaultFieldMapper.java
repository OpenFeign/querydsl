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

import com.querydsl.core.types.Path;
import java.util.List;
import java.util.Set;
import org.apache.lucene.document.DoubleField;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.FloatField;
import org.apache.lucene.document.IntField;
import org.apache.lucene.document.LongField;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.util.BytesRef;

/**
 * Stores every value and indexes it so that {@link LuceneSerializer} can query it:
 *
 * <ul>
 *   <li>{@code Integer}, {@code Short}, {@code Byte}, {@code Long}, {@code Float}, {@code Double}:
 *       {@code IntField}, {@code LongField}, {@code FloatField}, {@code DoubleField} (points and
 *       sortable doc values)
 *   <li>{@code String} paths given as keywords, and any other type via {@code toString()}: an
 *       untokenized {@code StringField}, sortable when single valued
 *   <li>other {@code String} paths: a tokenized {@code TextField}
 * </ul>
 */
public class DefaultFieldMapper implements LuceneFieldMapper {

  private final Set<Path<?>> keywords;

  public DefaultFieldMapper(Path<?>... keywords) {
    this.keywords = Set.of(keywords);
  }

  @Override
  public List<IndexableField> toFields(
      Path<?> path, String field, Object value, boolean multiValued) {
    if (value instanceof Number number) {
      var type = number.getClass();
      if (LuceneSerializer.isInt(type)) {
        return List.of(new IntField(field, number.intValue(), Store.YES));
      } else if (type == Long.class) {
        return List.of(new LongField(field, number.longValue(), Store.YES));
      } else if (type == Float.class) {
        return List.of(new FloatField(field, number.floatValue(), Store.YES));
      } else if (type == Double.class) {
        return List.of(new DoubleField(field, number.doubleValue(), Store.YES));
      }
      throw LuceneSerializer.unsupportedNumber(type);
    }
    var str = value.toString();
    if (value instanceof String && !keywords.contains(path)) {
      return List.of(new TextField(field, str, Store.YES));
    }
    if (multiValued) {
      return List.of(new StringField(field, str, Store.YES));
    }
    return List.of(
        new StringField(field, str, Store.YES), new SortedDocValuesField(field, new BytesRef(str)));
  }
}
