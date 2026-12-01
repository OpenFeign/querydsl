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
package com.querydsl.jpa.hibernate;

import com.querydsl.core.dml.UpdateClause;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.jpa.HQLTemplates;
import com.querydsl.jpa.JPQLSerializer;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.JPQLUpdateBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.LockMode;
import org.hibernate.Session;
import org.hibernate.StatelessSession;
import org.hibernate.query.Query;

/**
 * UpdateClause implementation for Hibernate
 *
 * @author tiwe
 */
public class HibernateUpdateClause implements UpdateClause<HibernateUpdateClause> {

  private final JPQLUpdateBuilder updateBuilder;

  private final SessionHolder session;

  private final JPQLTemplates templates;

  private final Map<Path<?>, LockMode> lockModes = new HashMap<>();

  public HibernateUpdateClause(Session session, EntityPath<?> entity) {
    this(new DefaultSessionHolder(session), entity, HQLTemplates.DEFAULT);
  }

  public HibernateUpdateClause(StatelessSession session, EntityPath<?> entity) {
    this(new StatelessSessionHolder(session), entity, HQLTemplates.DEFAULT);
  }

  public HibernateUpdateClause(Session session, EntityPath<?> entity, JPQLTemplates templates) {
    this(new DefaultSessionHolder(session), entity, templates);
  }

  public HibernateUpdateClause(
      SessionHolder session, EntityPath<?> entity, JPQLTemplates templates) {
    this.session = session;
    this.templates = templates;
    this.updateBuilder = new JPQLUpdateBuilder(entity);
  }

  @Override
  public long execute() {
    var serializer = updateBuilder.serializeUpdateInto(new JPQLSerializer(templates, null));

    Query query = session.createQuery(serializer.toString());
    for (Map.Entry<Path<?>, LockMode> entry : lockModes.entrySet()) {
      query.setLockMode(entry.getKey().toString(), entry.getValue());
    }
    HibernateUtil.setConstants(
        query, serializer.getConstants(), updateBuilder.getMetadata().getParams());
    return query.executeUpdate();
  }

  @Override
  public <T> HibernateUpdateClause set(Path<T> path, T value) {
    updateBuilder.set(path, value);
    return this;
  }

  @Override
  public <T> HibernateUpdateClause set(Path<T> path, Expression<? extends T> expression) {
    updateBuilder.set(path, expression);
    return this;
  }

  @Override
  public <T> HibernateUpdateClause setNull(Path<T> path) {
    updateBuilder.setNull(path);
    return this;
  }

  @Override
  public HibernateUpdateClause set(List<? extends Path<?>> paths, List<?> values) {
    updateBuilder.set(paths, values);
    return this;
  }

  @Override
  public HibernateUpdateClause where(Predicate... o) {
    updateBuilder.where(o);
    return this;
  }

  /**
   * Set the lock mode for the given path.
   *
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public HibernateUpdateClause setLockMode(Path<?> path, LockMode lockMode) {
    lockModes.put(path, lockMode);
    return this;
  }

  @Override
  public String toString() {
    return updateBuilder.serializeUpdateInto(new JPQLSerializer(templates, null)).toString();
  }

  @Override
  public boolean isEmpty() {
    return updateBuilder.hasNoAssignments();
  }
}
