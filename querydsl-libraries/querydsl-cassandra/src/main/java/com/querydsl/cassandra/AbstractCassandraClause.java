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
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.Nullable;

/**
 * Common part of the Cassandra DML clauses.
 *
 * @param <C> concrete clause type
 */
public abstract class AbstractCassandraClause<C extends AbstractCassandraClause<C>> {

  @Nullable private final CqlSession session;

  private final CqlTemplates templates;

  final CqlEntityPathBase<?> entity;

  @Nullable Long timestamp;

  @Nullable CqlIfClause ifClause;

  private Function<SimpleStatement, SimpleStatement> statementCustomizer = Function.identity();

  AbstractCassandraClause(
      @Nullable CqlSession session, CqlTemplates templates, CqlEntityPathBase<?> entity) {
    this.session = session;
    this.templates = templates;
    this.entity = entity;
  }

  @SuppressWarnings("unchecked")
  final C self() {
    return (C) this;
  }

  abstract void serialize(CqlSerializer serializer);

  /** Sets the write timestamp, in microseconds since the epoch. */
  public C usingTimestamp(long timestamp) {
    this.timestamp = timestamp;
    return self();
  }

  /**
   * Changes the statement before the driver runs it, for example its consistency level or timeout.
   * Customizers added by several calls are applied in order.
   */
  public C customizeStatement(UnaryOperator<SimpleStatement> customizer) {
    this.statementCustomizer = statementCustomizer.andThen(customizer);
    return self();
  }

  public SimpleStatement toStatement() {
    var serializer = new CqlSerializer(templates, entity);
    serialize(serializer);
    return CqlExecution.toStatement(serializer);
  }

  /**
   * Executes the statement.
   *
   * @return whether it was applied; always true unless the statement has an {@code IF} clause
   */
  public boolean execute() {
    return CqlExecution.executeCustomized(session, statementCustomizer, toStatement()).wasApplied();
  }

  @Override
  public String toString() {
    return toStatement().getQuery();
  }
}
