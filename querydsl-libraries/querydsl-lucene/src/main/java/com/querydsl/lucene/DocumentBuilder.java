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
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.BeanPath;
import com.querydsl.core.util.ReflectionUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.IndexableField;
import org.jetbrains.annotations.Nullable;

final class DocumentBuilder {

  private final LuceneSerializer serializer;

  private final LuceneFieldMapper mapper;

  private Document document = new Document();

  DocumentBuilder(LuceneSerializer serializer, LuceneFieldMapper mapper) {
    this.serializer = serializer;
    this.mapper = mapper;
  }

  String toFieldName(Path<?> path) {
    return serializer.toField(path);
  }

  void set(Path<?> path, @Nullable Object value) {
    var fieldName = serializer.toField(path);
    document.removeFields(fieldName);
    if (value instanceof Iterable<?> values) {
      for (Object element : values) {
        if (element != null) {
          mapper.toFields(path, fieldName, element, true).forEach(document::add);
        }
      }
    } else if (value != null) {
      mapper.toFields(path, fieldName, value, false).forEach(document::add);
    }
  }

  void populate(Path<?> entity, Object bean) {
    for (var pathField : entity.getClass().getFields()) {
      if (Modifier.isStatic(pathField.getModifiers())
          || !Path.class.isAssignableFrom(pathField.getType())) {
        continue;
      }
      var path = (Path<?>) readField(pathField, entity);
      if (path == null || path.getMetadata().getParent() != entity) {
        continue;
      }
      var value = readProperty(bean, path.getMetadata().getName());
      if (path instanceof BeanPath<?> embedded) {
        if (value != null) {
          populate(embedded, value);
        }
      } else {
        set(path, value);
      }
    }
  }

  private static Object readProperty(Object bean, String name) {
    var getter = ReflectionUtils.getGetterOrNull(bean.getClass(), name);
    if (getter != null) {
      getter.setAccessible(true);
      try {
        return getter.invoke(bean);
      } catch (ReflectiveOperationException e) {
        throw new QueryException(e);
      }
    }
    var beanField = ReflectionUtils.getFieldOrNull(bean.getClass(), name);
    if (beanField == null) {
      throw new IllegalArgumentException(
          "No property " + name + " on " + bean.getClass().getName());
    }
    return readField(beanField, bean);
  }

  private static Object readField(Field field, Object target) {
    try {
      field.setAccessible(true);
      return field.get(target);
    } catch (ReflectiveOperationException e) {
      throw new QueryException(e);
    }
  }

  void addField(IndexableField field) {
    document.add(field);
  }

  Document peek() {
    return document;
  }

  boolean isEmpty() {
    return document.getFields().isEmpty();
  }

  Document buildAndReset() {
    var built = document;
    document = new Document();
    return built;
  }
}
