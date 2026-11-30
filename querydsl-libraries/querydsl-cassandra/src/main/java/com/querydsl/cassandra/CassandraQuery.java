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
import com.datastax.oss.driver.api.core.cql.PagingState;
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import com.querydsl.cassandra.CqlColumnMetadata.Role;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.FactoryExpressionUtils;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.ProjectionRole;
import com.querydsl.core.types.Projections;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jetbrains.annotations.Nullable;

/**
 * A CQL {@code SELECT} over a single table. CQL has no joins, subqueries, {@code OFFSET} or {@code
 * HAVING}, so none are offered; predicates are combined with AND.
 *
 * <pre>{@code
 * List<User> users = new CassandraQuery<User>(session)
 *     .from(QUser.user)
 *     .where(QUser.user.id.eq(42L), QUser.user.createdAt.gt(since))
 *     .orderBy(QUser.user.createdAt.desc())
 *     .limit(10)
 *     .fetch();
 * }</pre>
 *
 * @param <T> result type
 */
public class CassandraQuery<T> {

  @Nullable private final CqlSession session;

  private final CqlTemplates templates;

  @Nullable private CqlEntityPathBase<?> entity;

  @Nullable private Expression<T> projection;

  private final List<Predicate> whereConditions = new ArrayList<>();

  private final List<Path<?>> groupBy = new ArrayList<>();

  private final List<OrderSpecifier<?>> orderBy = new ArrayList<>();

  @Nullable private AnnOrder annOrder;

  @Nullable private Long limit;

  @Nullable private Long perPartitionLimit;

  private boolean allowFiltering;

  private Function<SimpleStatement, SimpleStatement> statementCustomizer = Function.identity();

  public CassandraQuery(@Nullable CqlSession session) {
    this(session, CqlTemplates.DEFAULT);
  }

  public CassandraQuery(@Nullable CqlSession session, CqlTemplates templates) {
    this.session = session;
    this.templates = templates;
  }

  @SuppressWarnings("unchecked")
  public <U> CassandraQuery<U> select(Expression<U> expression) {
    projection = (Expression<T>) expression;
    return (CassandraQuery<U>) this;
  }

  public CassandraQuery<Tuple> select(Expression<?>... expressions) {
    return select(Projections.tuple(expressions));
  }

  public CassandraQuery<T> from(CqlEntityPathBase<?> entity) {
    if (this.entity != null && !this.entity.isSameTable(entity)) {
      throw new IllegalStateException("A CQL query reads from a single table");
    }
    this.entity = entity;
    return this;
  }

  public CassandraQuery<T> where(Predicate... predicates) {
    whereConditions.addAll(Arrays.asList(predicates));
    return this;
  }

  /** Orders by clustering columns, the only columns CQL can order by. */
  public CassandraQuery<T> orderBy(OrderSpecifier<?>... orders) {
    orderBy.addAll(Arrays.asList(orders));
    return this;
  }

  /** {@code ORDER BY column ANN OF ?}, which needs an SAI index on the column and a limit. */
  public CassandraQuery<T> orderByAnnOf(Path<float[]> vectorColumn, float[] vector) {
    annOrder = new AnnOrder(vectorColumn, vector);
    return this;
  }

  /** Groups by primary key columns, the only columns CQL can group by. */
  public CassandraQuery<T> groupBy(Path<?>... keys) {
    groupBy.addAll(Arrays.asList(keys));
    return this;
  }

  public CassandraQuery<T> limit(long limit) {
    this.limit = limit;
    return this;
  }

  public CassandraQuery<T> perPartitionLimit(long rowsPerPartition) {
    this.perPartitionLimit = rowsPerPartition;
    return this;
  }

  /**
   * Appends {@code ALLOW FILTERING}, so that non-key columns can be restricted. Cassandra may then
   * scan every partition.
   */
  public CassandraQuery<T> allowFiltering() {
    this.allowFiltering = true;
    return this;
  }

  /**
   * Changes the statement before the driver runs it, for example its consistency level or timeout.
   * Customizers added by several calls are applied in order.
   */
  public CassandraQuery<T> customizeStatement(UnaryOperator<SimpleStatement> customizer) {
    this.statementCustomizer = statementCustomizer.andThen(customizer);
    return this;
  }

  public SimpleStatement toStatement() {
    return buildSelectStatement(resolveProjection(), true, limit);
  }

  public List<T> fetch() {
    var rowMapper = CqlRowMapping.createRowMapper(resolveProjection());
    var results = new ArrayList<T>();
    customizeAndExecute(toStatement()).forEach(row -> results.add(rowMapper.apply(row)));
    return results;
  }

  public Stream<T> stream() {
    var rowMapper = CqlRowMapping.createRowMapper(resolveProjection());
    return StreamSupport.stream(customizeAndExecute(toStatement()).spliterator(), false)
        .map(rowMapper);
  }

  @Nullable
  public T fetchFirst() {
    var resolvedProjection = resolveProjection();
    var row = customizeAndExecute(buildSelectStatement(resolvedProjection, true, 1L)).one();
    return row != null ? CqlRowMapping.createRowMapper(resolvedProjection).apply(row) : null;
  }

  /**
   * @return the only result, or null when there is none
   * @throws NonUniqueResultException if there is more than one result
   */
  @Nullable
  public T fetchOne() {
    var resolvedProjection = resolveProjection();
    var rowLimit = limit != null ? Math.min(limit, 2L) : 2L;
    var resultSet = customizeAndExecute(buildSelectStatement(resolvedProjection, true, rowLimit));
    var rows = resultSet.all();
    if (rows.size() > 1) {
      throw new NonUniqueResultException();
    }
    return rows.isEmpty()
        ? null
        : CqlRowMapping.createRowMapper(resolvedProjection).apply(rows.get(0));
  }

  /** Counts the matching rows, ignoring {@code limit}. */
  public long fetchCount() {
    if (!groupBy.isEmpty() || perPartitionLimit != null) {
      var statement = buildSelectStatement(resolveProjection(), false, null);
      return StreamSupport.stream(customizeAndExecute(statement).spliterator(), false).count();
    }
    var countAllExpression = ExpressionUtils.operation(Long.class, Ops.AggOps.COUNT_ALL_AGG);
    var row = customizeAndExecute(buildSelectStatement(countAllExpression, false, null)).one();
    return row != null ? row.getLong(0) : 0L;
  }

  /** Fetches the first page of results. */
  public CqlPage<T> fetchPage(int pageSize) {
    return fetchPage(toStatement().setPageSize(pageSize));
  }

  /**
   * Fetches the page that follows a previous one. The driver rejects a paging state that belongs to
   * a different statement.
   */
  public CqlPage<T> fetchPage(int pageSize, PagingState pagingState) {
    return fetchPage(toStatement().setPageSize(pageSize).setPagingState(pagingState));
  }

  /**
   * Fetches the page that follows a previous one, from its raw paging state. Prefer {@link
   * #fetchPage(int, PagingState)}, which checks that the state belongs to this statement.
   */
  public CqlPage<T> fetchPage(int pageSize, ByteBuffer pagingState) {
    return fetchPage(toStatement().setPageSize(pageSize).setPagingState(pagingState));
  }

  private CqlPage<T> fetchPage(SimpleStatement statement) {
    var rowMapper = CqlRowMapping.createRowMapper(resolveProjection());
    var resultSet = customizeAndExecute(statement);
    var bufferedRowCount = resultSet.getAvailableWithoutFetching();
    var results = new ArrayList<T>(bufferedRowCount);
    var rows = resultSet.iterator();
    for (var i = 0; i < bufferedRowCount; i++) {
      results.add(rowMapper.apply(rows.next()));
    }
    var executionInfo = resultSet.getExecutionInfo();
    return new CqlPage<>(
        results, executionInfo.getPagingState(), executionInfo.getSafePagingState());
  }

  private ResultSet customizeAndExecute(SimpleStatement statement) {
    return CqlExecution.executeCustomized(session, statementCustomizer, statement);
  }

  private SimpleStatement buildSelectStatement(
      Expression<?> selectedExpression, boolean ordered, @Nullable Long rowLimit) {
    var table = requireEntity();
    List<OrderSpecifier<?>> orderSpecifiers = ordered ? orderBy : List.of();
    var nearestNeighbourOrder = ordered ? annOrder : null;
    if (nearestNeighbourOrder != null) {
      requireAnnCompatibleClauses(rowLimit);
    }
    for (OrderSpecifier<?> order : orderSpecifiers) {
      table.requireColumnRole(order.getTarget(), "ORDER BY", Role.CLUSTERING);
    }
    for (Path<?> key : groupBy) {
      table.requireColumnRole(key, "GROUP BY", Role.PARTITION_KEY, Role.CLUSTERING);
    }
    var serializer = new CqlSerializer(templates, table);
    serializer.append("select ").handle(selectedExpression).append(" from ");
    serializer.appendTableName();
    serializer.appendWhereClause(ExpressionUtils.allOf(whereConditions));
    if (!groupBy.isEmpty()) {
      serializer.append(" group by ").handle(", ", groupBy);
    }
    var first = true;
    for (OrderSpecifier<?> order : orderSpecifiers) {
      if (order.getNullHandling() != OrderSpecifier.NullHandling.Default) {
        throw new UnsupportedOperationException("CQL does not support NULLS FIRST/LAST: " + order);
      }
      serializer.append(first ? " order by " : ", ").handle(order.getTarget());
      serializer.append(order.isAscending() ? " asc" : " desc");
      first = false;
    }
    if (nearestNeighbourOrder != null) {
      serializer.append(" order by ").handle(nearestNeighbourOrder.vectorColumn());
      serializer.append(" ann of ").visitConstant(nearestNeighbourOrder.vector());
    }
    if (perPartitionLimit != null) {
      serializer.append(" per partition limit ").append(perPartitionLimit.toString());
    }
    if (rowLimit != null) {
      serializer.append(" limit ").append(rowLimit.toString());
    }
    if (allowFiltering) {
      serializer.append(" allow filtering");
    }
    return CqlExecution.toStatement(serializer);
  }

  private void requireAnnCompatibleClauses(@Nullable Long rowLimit) {
    if (!orderBy.isEmpty()) {
      throw new IllegalStateException("CQL cannot combine ANN ordering with orderBy: " + orderBy);
    }
    if (rowLimit == null) {
      throw new IllegalStateException("CQL requires a limit with ANN ordering, call limit() first");
    }
    if (!groupBy.isEmpty() || perPartitionLimit != null) {
      throw new IllegalStateException(
          "CQL does not support groupBy or perPartitionLimit with ANN ordering");
    }
  }

  @SuppressWarnings("unchecked")
  private Expression<T> resolveProjection() {
    var table = requireEntity();
    Expression<?> selected = projection != null ? projection : table;
    if (selected instanceof ProjectionRole<?> role) {
      selected = role.getProjection();
    }
    if (selected instanceof FactoryExpression<?> factory) {
      selected = FactoryExpressionUtils.wrap(factory);
    }
    return (Expression<T>) selected;
  }

  private CqlEntityPathBase<?> requireEntity() {
    if (entity == null) {
      throw new IllegalStateException("No table given, call from() first");
    }
    return entity;
  }

  @Override
  public String toString() {
    return entity != null ? toStatement().getQuery() : super.toString();
  }

  private record AnnOrder(Path<float[]> vectorColumn, float[] vector) {}
}
