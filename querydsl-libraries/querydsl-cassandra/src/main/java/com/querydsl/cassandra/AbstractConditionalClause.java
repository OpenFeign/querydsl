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
package com.querydsl.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.querydsl.cassandra.CqlIfClause.Kind;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Predicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Common part of {@code UPDATE} and {@code DELETE}: a {@code WHERE} clause that must restrict the
 * full partition key, and an optional {@code IF} clause.
 *
 * @param <C> concrete clause type
 */
public abstract class AbstractConditionalClause<C extends AbstractConditionalClause<C>>
    extends AbstractCassandraClause<C> {

  private final List<Predicate> whereConditions = new ArrayList<>();

  AbstractConditionalClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<?> entity) {
    super(session, templates, entity);
  }

  public C where(Predicate... predicates) {
    whereConditions.addAll(Arrays.asList(predicates));
    return self();
  }

  /** Makes the statement a lightweight transaction that only applies if the row exists. */
  public C ifExists() {
    if (ifClause != null && ifClause.kind() == Kind.CONDITIONS) {
      throw new IllegalStateException("IF EXISTS cannot be combined with IF conditions");
    }
    ifClause = CqlIfClause.EXISTS;
    return self();
  }

  /**
   * Makes the statement a lightweight transaction that only applies if all conditions hold. Unlike
   * {@code where}, the conditions may use {@code ne}.
   */
  public C onlyIf(Predicate... predicates) {
    if (ifClause != null && ifClause.kind() == Kind.EXISTS) {
      throw new IllegalStateException("IF conditions cannot be combined with IF EXISTS");
    }
    var conditions = Arrays.asList(predicates);
    ifClause = ifClause == null ? CqlIfClause.conditions(conditions) : ifClause.and(conditions);
    return self();
  }

  Predicate requireWherePredicate(String statementKind) {
    var wherePredicate = ExpressionUtils.allOf(whereConditions);
    entity.requirePartitionKey(wherePredicate, statementKind);
    return wherePredicate;
  }
}
