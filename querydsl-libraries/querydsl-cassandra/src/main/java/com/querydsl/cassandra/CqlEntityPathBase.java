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

import com.datastax.oss.driver.api.core.CqlIdentifier;
import com.querydsl.cassandra.CqlColumnMetadata.Role;
import com.querydsl.core.types.Constant;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.Operation;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.ProjectionRole;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.EntityPathBase;
import com.querydsl.core.types.dsl.PathInits;
import java.io.Serial;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * Base class of the generated query types for Cassandra tables. The generated constructors register
 * the table name and the CQL name and primary key role of every property.
 *
 * @param <T> entity type
 */
public class CqlEntityPathBase<T> extends EntityPathBase<T> implements ProjectionRole<T> {

  @Serial private static final long serialVersionUID = 1L;

  @Nullable private CqlIdentifier keyspace;

  @Nullable private CqlIdentifier tableName;

  private final Map<Path<?>, CqlColumnMetadata> columnMetadataByPath = new LinkedHashMap<>();

  @Nullable private transient FactoryExpression<T> projection;

  public CqlEntityPathBase(Class<? extends T> type, String variable) {
    super(type, variable);
  }

  public CqlEntityPathBase(Class<? extends T> type, PathMetadata metadata) {
    super(type, metadata);
  }

  public CqlEntityPathBase(Class<? extends T> type, PathMetadata metadata, PathInits inits) {
    super(type, metadata, inits);
  }

  protected void setTable(@Nullable String keyspace, String tableName) {
    this.keyspace = keyspace != null ? CqlIdentifier.fromCql(keyspace) : null;
    this.tableName = CqlIdentifier.fromCql(tableName);
  }

  protected void addColumn(Path<?> path, String cqlName) {
    columnMetadataByPath.put(
        path, new CqlColumnMetadata(CqlIdentifier.fromCql(cqlName), Role.REGULAR, 0));
  }

  protected void addPartitionKey(Path<?> path, String cqlName, int position) {
    columnMetadataByPath.put(
        path, new CqlColumnMetadata(CqlIdentifier.fromCql(cqlName), Role.PARTITION_KEY, position));
  }

  protected void addClusteringColumn(Path<?> path, String cqlName, int position) {
    columnMetadataByPath.put(
        path, new CqlColumnMetadata(CqlIdentifier.fromCql(cqlName), Role.CLUSTERING, position));
  }

  /** The keyspace of this table, or empty to use the keyspace of the session. */
  public Optional<CqlIdentifier> getKeyspace() {
    return Optional.ofNullable(keyspace);
  }

  public CqlIdentifier getTableName() {
    if (tableName == null) {
      throw new IllegalStateException(getType().getName() + " has no Cassandra table metadata");
    }
    return tableName;
  }

  public List<Path<?>> getColumnPaths() {
    return List.copyOf(columnMetadataByPath.keySet());
  }

  public Optional<CqlColumnMetadata> getColumnMetadata(Path<?> path) {
    return Optional.ofNullable(columnMetadataByPath.get(path));
  }

  public List<Path<?>> getPartitionKeyPaths() {
    return getSortedKeyColumnPaths(Role.PARTITION_KEY);
  }

  public List<Path<?>> getClusteringColumnPaths() {
    return getSortedKeyColumnPaths(Role.CLUSTERING);
  }

  /**
   * Projection of all columns into the entity: the canonical constructor for records, field access
   * otherwise.
   */
  @Override
  public FactoryExpression<T> getProjection() {
    if (projection == null) {
      Class<? extends T> type = getType();
      if (type.isRecord()) {
        var components = type.getRecordComponents();
        var parameterTypes =
            Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
        var constructorArguments =
            Arrays.stream(components)
                .map(component -> getColumnPathByPropertyName(component.getName()))
                .toArray(Expression<?>[]::new);
        projection = Projections.constructor(type, parameterTypes, constructorArguments);
      } else {
        projection =
            Projections.fields(type, columnMetadataByPath.keySet().toArray(new Expression<?>[0]));
      }
    }
    return projection;
  }

  boolean isSameTable(CqlEntityPathBase<?> other) {
    return getClass().equals(other.getClass())
        && getTableName().equals(other.getTableName())
        && getKeyspace().equals(other.getKeyspace());
  }

  void requireColumnRole(Expression<?> expression, String clause, Role... roles) {
    var role =
        expression instanceof Path<?> path
            ? getColumnMetadata(path).map(CqlColumnMetadata::role).orElse(null)
            : null;
    if (role == null || !Arrays.asList(roles).contains(role)) {
      throw new IllegalArgumentException(
          "%s only accepts %s columns of %s: %s"
              .formatted(clause, Arrays.toString(roles), getTableName(), expression));
    }
  }

  void requireNonKeyColumns(Collection<Path<?>> paths, String action) {
    for (Path<?> path : paths) {
      if (getColumnMetadata(path).map(CqlColumnMetadata::isPrimaryKey).orElse(false)) {
        throw new IllegalArgumentException(
            "Primary key column %s cannot be %s".formatted(path, action));
      }
    }
  }

  void requirePartitionKey(@Nullable Predicate where, String statementKind) {
    var partitionKey = getPartitionKeyPaths();
    if (partitionKey.isEmpty()) {
      throw new IllegalStateException(
          "%s has no partition key metadata".formatted(getType().getName()));
    }
    var restrictedKeyColumns = new HashSet<Path<?>>();
    collectKeyRestrictions(where, restrictedKeyColumns);
    for (Path<?> key : partitionKey) {
      if (!restrictedKeyColumns.contains(key)) {
        throw new IllegalStateException(
            "%s on %s must restrict every partition key column with eq or in, missing %s"
                .formatted(statementKind, getTableName(), key));
      }
    }
  }

  private static void collectKeyRestrictions(
      @Nullable Expression<?> expression, Set<Path<?>> restrictedKeyColumns) {
    if (expression instanceof Operation<?> operation) {
      var operator = operation.getOperator();
      if (operator == Ops.AND) {
        operation.getArgs().forEach(arg -> collectKeyRestrictions(arg, restrictedKeyColumns));
      } else if ((operator == Ops.EQ || operator == Ops.IN)
          && operation.getArg(0) instanceof Path<?> path
          && (operation.getArg(1) instanceof Constant<?>
              || operation.getArg(1) instanceof ParamExpression<?>)) {
        restrictedKeyColumns.add(path);
      }
    }
  }

  private Path<?> getColumnPathByPropertyName(String propertyName) {
    return columnMetadataByPath.keySet().stream()
        .filter(path -> path.getMetadata().getName().equals(propertyName))
        .findFirst()
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "Record component %s has no column".formatted(propertyName)));
  }

  private List<Path<?>> getSortedKeyColumnPaths(Role role) {
    var keyPaths = new ArrayList<Path<?>>();
    columnMetadataByPath.forEach(
        (path, columnMetadata) -> {
          if (columnMetadata.role() == role) {
            keyPaths.add(path);
          }
        });
    keyPaths.sort(Comparator.comparingInt(path -> columnMetadataByPath.get(path).position()));
    return Collections.unmodifiableList(keyPaths);
  }
}
