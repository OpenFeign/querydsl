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
import java.nio.ByteBuffer;
import java.util.List;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.KnnFloatVectorField;
import org.apache.lucene.document.SortedDocValuesField;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.index.VectorSimilarityFunction;
import org.apache.lucene.util.BytesRef;

/**
 * Stores every value and indexes it the way {@link LuceneSerializer} queries it, choosing the field
 * kind from the declared path type:
 *
 * <ul>
 *   <li>{@code Integer}, {@code Short}, {@code Byte}, {@code Long}, {@code Float}, {@code Double}:
 *       {@code IntField}, {@code LongField}, {@code FloatField}, {@code DoubleField} (points and
 *       sortable doc values)
 *   <li>keyword paths of the serializer, and any other type via {@code toString()}: an untokenized
 *       {@code StringField}, sortable when single valued
 *   <li>other {@code String} paths: a tokenized {@code TextField}
 *   <li>{@code float[]} paths: a {@code KnnFloatVectorField}, stored as bytes for {@link #toVector}
 * </ul>
 */
public class DefaultFieldMapper implements LuceneFieldMapper {

  private final LuceneSerializer serializer;

  private final VectorSimilarityFunction vectorSimilarity;

  public DefaultFieldMapper(LuceneSerializer serializer) {
    this(serializer, VectorSimilarityFunction.EUCLIDEAN);
  }

  public DefaultFieldMapper(
      LuceneSerializer serializer, VectorSimilarityFunction vectorSimilarity) {
    this.serializer = serializer;
    this.vectorSimilarity = vectorSimilarity;
  }

  /** Reads a vector stored by this mapper */
  public static float[] toVector(IndexableField storedField) {
    var bytes = storedField.binaryValue();
    var vector = new float[bytes.length / Float.BYTES];
    ByteBuffer.wrap(bytes.bytes, bytes.offset, bytes.length).asFloatBuffer().get(vector);
    return vector;
  }

  @Override
  public List<IndexableField> toFields(
      Path<?> path, String fieldName, Object pathValue, boolean multiValued) {
    var valueType = LuceneSerializer.valueType(path);
    if (valueType == float[].class) {
      if (!(pathValue instanceof float[] vector)) {
        throw typeMismatch(path, pathValue, valueType);
      }
      var bytes = ByteBuffer.allocate(vector.length * Float.BYTES);
      bytes.asFloatBuffer().put(vector);
      return List.of(
          new KnnFloatVectorField(fieldName, vector, vectorSimilarity),
          new StoredField(fieldName, bytes.array()));
    }
    if (Number.class.isAssignableFrom(valueType)) {
      var pointType = PointType.of(valueType);
      if (!(pathValue instanceof Number number)) {
        throw typeMismatch(path, pathValue, valueType);
      }
      return List.of(pointType.field(fieldName, pointType.narrow(number)));
    }
    if (!valueType.isInstance(pathValue)) {
      throw typeMismatch(path, pathValue, valueType);
    }
    if (serializer.isKeyword(path)) {
      return keyword(fieldName, pathValue.toString(), !multiValued);
    }
    return List.of(new TextField(fieldName, (String) pathValue, Store.YES));
  }

  static List<IndexableField> keyword(String fieldName, String stringValue, boolean sortable) {
    var field = new StringField(fieldName, stringValue, Store.YES);
    if (!sortable) {
      return List.of(field);
    }
    return List.of(field, new SortedDocValuesField(fieldName, new BytesRef(stringValue)));
  }

  private static IllegalArgumentException typeMismatch(
      Path<?> path, Object pathValue, Class<?> valueType) {
    return new IllegalArgumentException(
        pathValue.getClass().getName()
            + " value "
            + pathValue
            + " cannot be written to "
            + path
            + ", which holds "
            + valueType.getName());
  }
}
