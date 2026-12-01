/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.jpa;

import com.querydsl.core.JoinType;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.support.QueryMixin;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.Expressions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/** Target, assignments and filter of a JPQL update, shared by the update clause implementations. */
@Deprecated
public final class JPQLUpdateBuilder {

  private final QueryMixin<?> queryMixin = new JPAQueryMixin<Void>();

  private final Map<Path<?>, Expression<?>> updates = new LinkedHashMap<>();

  public JPQLUpdateBuilder(EntityPath<?> entity) {
    queryMixin.addJoin(JoinType.DEFAULT, entity);
  }

  public <T> void set(Path<T> path, @Nullable T value) {
    if (value != null) {
      updates.put(path, Expressions.constant(value));
    } else {
      setNull(path);
    }
  }

  public <T> void set(Path<T> path, @Nullable Expression<? extends T> expression) {
    if (expression != null) {
      updates.put(path, expression);
    } else {
      setNull(path);
    }
  }

  public <T> void setNull(Path<T> path) {
    updates.put(path, Expressions.nullExpression(path));
  }

  public void set(List<? extends Path<?>> paths, List<?> values) {
    for (var i = 0; i < paths.size(); i++) {
      if (values.get(i) != null) {
        updates.put(paths.get(i), Expressions.constant(values.get(i)));
      } else {
        setNull(paths.get(i));
      }
    }
  }

  public void where(Predicate... predicates) {
    for (Predicate predicate : predicates) {
      queryMixin.where(predicate);
    }
  }

  public QueryMetadata getMetadata() {
    return queryMixin.getMetadata();
  }

  public <S extends JPQLSerializer> S serializeUpdateInto(S serializer) {
    serializer.serializeForUpdate(queryMixin.getMetadata(), updates);
    return serializer;
  }

  public boolean hasNoAssignments() {
    return updates.isEmpty();
  }
}
