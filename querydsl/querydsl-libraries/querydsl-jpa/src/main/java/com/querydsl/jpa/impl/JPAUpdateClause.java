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
package com.querydsl.jpa.impl;

import com.querydsl.core.dml.UpdateClause;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.jpa.JPQLSerializer;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.JPQLUpdateBuilder;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * UpdateClause implementation for JPA
 *
 * @author tiwe
 */
@Deprecated
public class JPAUpdateClause implements UpdateClause<JPAUpdateClause> {

  private final JPQLUpdateBuilder updateBuilder;

  private final EntityManager entityManager;

  private final JPQLTemplates templates;

  @Nullable private LockModeType lockMode;

  public JPAUpdateClause(EntityManager em, EntityPath<?> entity) {
    this(em, entity, JPAProvider.getTemplates(em));
  }

  public JPAUpdateClause(EntityManager em, EntityPath<?> entity, JPQLTemplates templates) {
    this.entityManager = em;
    this.templates = templates;
    this.updateBuilder = new JPQLUpdateBuilder(entity);
  }

  @Override
  public long execute() {
    var serializer =
        updateBuilder.serializeUpdateInto(new JPQLSerializer(templates, entityManager));

    var query = entityManager.createQuery(serializer.toString());
    if (lockMode != null) {
      query.setLockMode(lockMode);
    }
    JPAUtil.setConstants(query, serializer.getConstants(), updateBuilder.getMetadata().getParams());
    return query.executeUpdate();
  }

  @Override
  public <T> JPAUpdateClause set(Path<T> path, T value) {
    updateBuilder.set(path, value);
    return this;
  }

  @Override
  public <T> JPAUpdateClause set(Path<T> path, Expression<? extends T> expression) {
    updateBuilder.set(path, expression);
    return this;
  }

  @Override
  public <T> JPAUpdateClause setNull(Path<T> path) {
    updateBuilder.setNull(path);
    return this;
  }

  @Override
  public JPAUpdateClause set(List<? extends Path<?>> paths, List<?> values) {
    updateBuilder.set(paths, values);
    return this;
  }

  @Override
  public JPAUpdateClause where(Predicate... o) {
    updateBuilder.where(o);
    return this;
  }

  public JPAUpdateClause setLockMode(LockModeType lockMode) {
    this.lockMode = lockMode;
    return this;
  }

  @Override
  public String toString() {
    return updateBuilder
        .serializeUpdateInto(new JPQLSerializer(templates, entityManager))
        .toString();
  }

  @Override
  public boolean isEmpty() {
    return updateBuilder.hasNoAssignments();
  }
}
