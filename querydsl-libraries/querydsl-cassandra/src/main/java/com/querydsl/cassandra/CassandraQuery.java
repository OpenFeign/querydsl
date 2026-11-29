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
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import com.querydsl.cassandra.CqlColumnMetadata.Role;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.Tuple;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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

  private final List<Predicate> where = new ArrayList<>();

  private final List<Path<?>> groupBy = new ArrayList<>();

  private final List<OrderSpecifier<?>> orderBy = new ArrayList<>();

  @Nullable private Long limit;

  @Nullable private Long perPartitionLimit;

  private boolean allowFiltering;

  private UnaryOperator<SimpleStatement> statementCustomizer = UnaryOperator.identity();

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
    if (this.entity != null && !this.entity.equals(entity)) {
      throw new IllegalStateException("A CQL query reads from a single table");
    }
    this.entity = entity;
    return this;
  }

  public CassandraQuery<T> where(Predicate... predicates) {
    where.addAll(Arrays.asList(predicates));
    return this;
  }

  /** Orders by clustering columns, the only columns CQL can order by. */
  public CassandraQuery<T> orderBy(OrderSpecifier<?>... orders) {
    orderBy.addAll(Arrays.asList(orders));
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

  public CassandraQuery<T> perPartitionLimit(long limit) {
    this.perPartitionLimit = limit;
    return this;
  }

  /** Appends {@code ALLOW FILTERING}, so that non-key columns can be restricted. */
  public CassandraQuery<T> allowFiltering() {
    this.allowFiltering = true;
    return this;
  }

  /** Customizes the statement before execution, for example its consistency level or timeout. */
  public CassandraQuery<T> statement(UnaryOperator<SimpleStatement> customizer) {
    this.statementCustomizer = customizer;
    return this;
  }

  public SimpleStatement toStatement() {
    return toStatement(resolvedProjection(), orderBy, limit);
  }

  public List<T> fetch() {
    var mapper = CqlRows.mapper(resolvedProjection());
    var results = new ArrayList<T>();
    execute(toStatement()).forEach(row -> results.add(mapper.apply(row)));
    return results;
  }

  public Stream<T> stream() {
    var mapper = CqlRows.mapper(resolvedProjection());
    return StreamSupport.stream(execute(toStatement()).spliterator(), false).map(mapper);
  }

  @Nullable
  public T fetchFirst() {
    var projection = resolvedProjection();
    var row = execute(toStatement(projection, orderBy, 1L)).one();
    return row != null ? CqlRows.mapper(projection).apply(row) : null;
  }

  /**
   * @return the only result, or null when there is none
   * @throws NonUniqueResultException if there is more than one result
   */
  @Nullable
  public T fetchOne() {
    var projection = resolvedProjection();
    var rows = execute(toStatement(projection, orderBy, limit != null ? Math.min(limit, 2L) : 2L));
    var all = rows.all();
    if (all.size() > 1) {
      throw new NonUniqueResultException();
    }
    return all.isEmpty() ? null : CqlRows.mapper(projection).apply(all.get(0));
  }

  /** Counts the matching rows, ignoring {@code limit}. */
  public long fetchCount() {
    if (!groupBy.isEmpty() || perPartitionLimit != null) {
      var statement = toStatement(resolvedProjection(), List.of(), null);
      return StreamSupport.stream(execute(statement).spliterator(), false).count();
    }
    var count = ExpressionUtils.operation(Long.class, Ops.AggOps.COUNT_ALL_AGG);
    var row = execute(toStatement(count, List.of(), null)).one();
    return row != null ? row.getLong(0) : 0L;
  }

  /**
   * Fetches a single page of results.
   *
   * @param pageSize number of rows per page
   * @param pagingState state returned by the previous page, or null for the first page
   */
  public CqlPage<T> fetchPage(int pageSize, @Nullable ByteBuffer pagingState) {
    var mapper = CqlRows.mapper(resolvedProjection());
    var statement = toStatement().setPageSize(pageSize).setPagingState(pagingState);
    var resultSet = execute(statement);
    var available = resultSet.getAvailableWithoutFetching();
    var results = new ArrayList<T>(available);
    var rows = resultSet.iterator();
    for (var i = 0; i < available; i++) {
      results.add(mapper.apply(rows.next()));
    }
    return new CqlPage<>(results, resultSet.getExecutionInfo().getPagingState());
  }

  private ResultSet execute(SimpleStatement statement) {
    return CqlStatements.execute(session, statementCustomizer, statement);
  }

  private SimpleStatement toStatement(
      Expression<?> projection, List<OrderSpecifier<?>> orders, @Nullable Long newLimit) {
    var table = requireEntity();
    for (OrderSpecifier<?> order : orders) {
      requireRole(table, order.getTarget(), "ORDER BY", Role.CLUSTERING);
    }
    for (Path<?> key : groupBy) {
      requireRole(table, key, "GROUP BY", Role.PARTITION_KEY, Role.CLUSTERING);
    }
    var serializer = new CqlSerializer(templates, table);
    serializer.serializeSelect(
        projection,
        ExpressionUtils.allOf(where),
        groupBy,
        orders,
        perPartitionLimit,
        newLimit,
        allowFiltering);
    return CqlStatements.toStatement(serializer);
  }

  private static void requireRole(
      CqlEntityPathBase<?> table, Expression<?> expression, String clause, Role... roles) {
    var role =
        expression instanceof Path<?> path
            ? table.getColumnMetadata(path).map(CqlColumnMetadata::role).orElse(null)
            : null;
    if (role == null || !Arrays.asList(roles).contains(role)) {
      throw new IllegalArgumentException(
          "%s only accepts %s columns of %s: %s"
              .formatted(clause, Arrays.toString(roles), table.getTableName(), expression));
    }
  }

  @SuppressWarnings("unchecked")
  private Expression<T> resolvedProjection() {
    var table = requireEntity();
    if (projection == null || projection.equals(table)) {
      return (Expression<T>) table.projection();
    }
    return projection;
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
}
