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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.util.MathUtils;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.apache.lucene.document.Document;

final class DocumentProjection<T> implements Function<Document, T> {

  private final FactoryExpression<T> projection;

  private final List<String> fieldNames;

  DocumentProjection(LuceneSerializer serializer, FactoryExpression<T> projection) {
    this.projection = projection;
    this.fieldNames =
        projection.getArgs().stream()
            .map(projectionArg -> serializer.toField(requirePath(projectionArg)))
            .toList();
  }

  private static Path<?> requirePath(Expression<?> projectionArg) {
    LuceneSerializer.rejectVectorDistance(projectionArg);
    if (projectionArg instanceof Path<?> path) {
      return path;
    }
    throw new UnsupportedOperationException(
        "Lucene projections can only read stored fields, not " + projectionArg);
  }

  Set<String> fields() {
    return new HashSet<>(fieldNames);
  }

  @Override
  public T apply(Document document) {
    var args = projection.getArgs();
    var values = new Object[args.size()];
    for (var i = 0; i < values.length; i++) {
      values[i] = readProjectedValue(document, fieldNames.get(i), args.get(i).getType());
    }
    return projection.newInstance(values);
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static Object readProjectedValue(Document document, String fieldName, Class<?> type) {
    var indexableField = document.getField(fieldName);
    if (indexableField == null) {
      return null;
    }
    if (type == String.class) {
      return indexableField.stringValue();
    }
    if (type == float[].class) {
      return DefaultFieldMapper.toVector(indexableField);
    }
    var number = indexableField.numericValue();
    if (number != null && Number.class.isAssignableFrom(type)) {
      return MathUtils.cast(number, (Class) type);
    }
    return number != null ? number : indexableField.stringValue();
  }
}
