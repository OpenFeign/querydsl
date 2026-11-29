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
import java.util.function.Function;
import org.apache.lucene.document.Document;

final class DocumentProjection<T> implements Function<Document, T> {

  private final LuceneSerializer serializer;

  private final FactoryExpression<T> projection;

  DocumentProjection(LuceneSerializer serializer, FactoryExpression<T> projection) {
    this.serializer = serializer;
    this.projection = projection;
  }

  @Override
  public T apply(Document document) {
    var args = projection.getArgs();
    var values = new Object[args.size()];
    for (var i = 0; i < values.length; i++) {
      values[i] = value(document, args.get(i));
    }
    return projection.newInstance(values);
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private Object value(Document document, Expression<?> arg) {
    var field = document.getField(serializer.toField((Path<?>) arg));
    if (field == null) {
      return null;
    }
    var number = field.numericValue();
    if (number != null && Number.class.isAssignableFrom(arg.getType())) {
      return MathUtils.cast(number, (Class) arg.getType());
    }
    return number != null && arg.getType() != String.class ? number : field.stringValue();
  }
}
