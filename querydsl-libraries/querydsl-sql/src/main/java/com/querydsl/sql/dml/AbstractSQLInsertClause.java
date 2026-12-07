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
package com.querydsl.sql.dml;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.JoinType;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.Tuple;
import com.querydsl.core.dml.InsertClause;
import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.SubQueryExpression;
import com.querydsl.core.util.CollectionUtils;
import com.querydsl.core.util.ResultSetAdapter;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLBindings;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.SQLSerializer;
import com.querydsl.sql.types.Null;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.jetbrains.annotations.Nullable;

/**
 * Provides a base class for dialect-specific INSERT clauses.
 *
 * @author tiwe
 * @param <C> The type extending this class.
 */
public abstract class AbstractSQLInsertClause<C extends AbstractSQLInsertClause<C>>
    extends AbstractSQLClause<C> implements InsertClause<C> {

  protected static final Logger logger = Logger.getLogger(AbstractSQLInsertClause.class.getName());

  protected final RelationalPath<?> entity;

  protected final QueryMetadata metadata = new DefaultQueryMetadata();

  @Nullable protected SubQueryExpression<?> subQuery;

  @Nullable protected SQLQuery<?> subQueryBuilder;

  protected final List<SQLInsertBatch> batches = new ArrayList<>();

  protected final List<Path<?>> columns = new ArrayList<>();

  protected final List<Expression<?>> values = new ArrayList<>();

  protected transient String queryString;

  protected transient List<Object> constants;

  protected transient boolean batchToBulk;

  @Nullable private SQLOnConflict<C> onConflict;

  public AbstractSQLInsertClause(
      Connection connection,
      Configuration configuration,
      RelationalPath<?> entity,
      SQLQuery<?> subQuery) {
    this(connection, configuration, entity);
    this.subQueryBuilder = subQuery;
  }

  public AbstractSQLInsertClause(
      Connection connection, Configuration configuration, RelationalPath<?> entity) {
    super(configuration, connection);
    this.entity = entity;
    metadata.addJoin(JoinType.DEFAULT, entity);
  }

  public AbstractSQLInsertClause(
      Supplier<Connection> connection,
      Configuration configuration,
      RelationalPath<?> entity,
      SQLQuery<?> subQuery) {
    this(connection, configuration, entity);
    this.subQueryBuilder = subQuery;
  }

  public AbstractSQLInsertClause(
      Supplier<Connection> connection, Configuration configuration, RelationalPath<?> entity) {
    super(configuration, connection);
    this.entity = entity;
    metadata.addJoin(JoinType.DEFAULT, entity);
  }

  /**
   * Add the given String literal at the given position as a query flag
   *
   * @param position position
   * @param flag query flag
   * @return the current object
   */
  public C addFlag(Position position, String flag) {
    metadata.addFlag(new QueryFlag(position, flag));
    return (C) this;
  }

  /**
   * Add the given Expression at the given position as a query flag
   *
   * @param position position
   * @param flag query flag
   * @return the current object
   */
  public C addFlag(Position position, Expression<?> flag) {
    metadata.addFlag(new QueryFlag(position, flag));
    return (C) this;
  }

  /**
   * Add the current state of bindings as a batch item
   *
   * @return the current object
   */
  public C addBatch() {
    if (subQueryBuilder != null) {
      subQuery = subQueryBuilder.select(values.toArray(new Expression[0])).clone();
      values.clear();
    }
    batches.add(new SQLInsertBatch(columns, values, subQuery));
    columns.clear();
    values.clear();
    subQuery = null;
    return (C) this;
  }

  /**
   * Set whether batches should be optimized into a single bulk operation. Will revert to batches,
   * if bulk is not supported
   */
  public void setBatchToBulk(boolean b) {
    this.batchToBulk = b && configuration.getTemplates().isBatchToBulkSupported();
  }

  @Override
  public void clear() {
    batches.clear();
    columns.clear();
    values.clear();
    subQuery = null;
  }

  @Override
  public C columns(Path<?>... columns) {
    this.columns.addAll(Arrays.asList(columns));
    return (C) this;
  }

  /** Without columns any conflict matches; PostgreSQL accepts this only with DO NOTHING. */
  public SQLOnConflict<C> onConflict(Path<?>... columns) {
    return new SQLOnConflict<>((C) this, Arrays.asList(columns), null);
  }

  public SQLOnConflict<C> onConflictOnConstraint(String constraint) {
    return new SQLOnConflict<>((C) this, Collections.emptyList(), constraint);
  }

  C setOnConflict(SQLOnConflict<C> onConflict) {
    this.onConflict = onConflict;
    return (C) this;
  }

  @Override
  protected SQLSerializer createSerializer() {
    var serializer = super.createSerializer();
    serializer.setOnConflict(onConflict);
    return serializer;
  }

  /**
   * Execute the clause and return the generated key of the first row, or null if no rows were
   * created. The path only selects the result type: the value is the primary key (or the driver's
   * generated key), never another column. Use {@link #returning(Expression)} for other columns.
   *
   * @param <T>
   * @param path path whose type the key is read as
   * @return generated key
   */
  @SuppressWarnings("unchecked")
  @Nullable
  public <T> T executeWithKey(Path<T> path) {
    return executeWithKey((Class<T>) path.getType(), path);
  }

  /**
   * Execute the clause and return the generated key cast to the given type. If no rows were
   * created, null is returned, otherwise the key of the first row is returned.
   *
   * @param <T>
   * @param type type of key
   * @return generated key
   */
  public <T> T executeWithKey(Class<T> type) {
    return executeWithKey(type, null);
  }

  protected <T> T executeWithKey(Class<T> type, @Nullable Path<T> path) {
    ResultSet rs = null;
    try {
      rs = executeWithKeys();
      if (rs.next()) {
        return configuration.get(rs, path, 1, type);
      } else {
        return null;
      }
    } catch (SQLException e) {
      throw configuration.translate(e);
    } finally {
      if (rs != null) {
        close(rs);
      }
      reset();
    }
  }

  /**
   * Execute the clause and return the generated key of each created row. The path only selects the
   * result type: the values are the primary keys (or the driver's generated keys), never another
   * column. Use {@link #returning(Expression)} for other columns.
   *
   * @param <T>
   * @param path path whose type the keys are read as
   * @return generated keys
   */
  @SuppressWarnings("unchecked")
  public <T> List<T> executeWithKeys(Path<T> path) {
    return executeWithKeys((Class<T>) path.getType(), path);
  }

  public <T> List<T> executeWithKeys(Class<T> type) {
    return executeWithKeys(type, null);
  }

  protected <T> List<T> executeWithKeys(Class<T> type, @Nullable Path<T> path) {
    ResultSet rs = null;
    try {
      rs = executeWithKeys();
      List<T> rv = new ArrayList<>();
      while (rs.next()) {
        rv.add(configuration.get(rs, path, 1, type));
      }
      return rv;
    } catch (SQLException e) {
      throw configuration.translate(e);
    } finally {
      if (rs != null) {
        close(rs);
      }
      reset();
    }
  }

  /** Return the given projection for each inserted row, where the dialect supports RETURNING */
  public <T> SQLReturning<T> returning(Expression<T> expr) {
    var projection = SQLReturning.projection(expr);
    return new SQLReturning<>(
        () ->
            executeReturning(
                metadata,
                entity,
                () -> serializeReturning(projection),
                projection,
                () -> {
                  if (batches.isEmpty()) {
                    listeners.notifyInsert(entity, metadata, columns, values, subQuery);
                  } else {
                    listeners.notifyInserts(entity, metadata, batches);
                  }
                }),
        () -> createBindings(metadata, serializeReturning(projection)));
  }

  public SQLReturning<Tuple> returning(Expression<?>... exprs) {
    return returning(Projections.tuple(exprs));
  }

  protected List<SQLSerializer> serializeReturning(Expression<?> projection) {
    var returningMetadata = metadata.clone();
    returningMetadata.setProjection(projection);
    List<SQLSerializer> rv = new ArrayList<>();
    if (batches.isEmpty()) {
      var serializer = createSerializer();
      if (subQueryBuilder != null) {
        serializer.serializeInsert(
            returningMetadata,
            entity,
            columns,
            Collections.emptyList(),
            subQueryBuilder.select(values.toArray(new Expression[0])).clone());
      } else {
        serializer.serializeInsert(returningMetadata, entity, columns, values, subQuery);
      }
      rv.add(serializer);
    } else if (batchToBulk) {
      var serializer = createSerializer();
      serializer.serializeInsert(returningMetadata, entity, batches);
      rv.add(serializer);
    } else {
      for (SQLInsertBatch batch : batches) {
        var serializer = createSerializer();
        serializer.serializeInsert(
            returningMetadata, entity, batch.getColumns(), batch.getValues(), batch.getSubQuery());
        rv.add(serializer);
      }
    }
    return rv;
  }

  protected PreparedStatement createStatement(boolean withKeys) throws SQLException {
    listeners.preRender(context);
    var serializer = createSerializer();
    if (subQueryBuilder != null) {
      subQuery = subQueryBuilder.select(values.toArray(new Expression[0])).clone();
      values.clear();
    }

    if (!batches.isEmpty() && batchToBulk) {
      serializer.serializeInsert(metadata, entity, batches);
    } else {
      serializer.serializeInsert(metadata, entity, columns, values, subQuery);
    }
    context.addSQL(createBindings(metadata, serializer));
    listeners.rendered(context);
    return prepareStatementAndSetParameters(serializer, withKeys);
  }

  protected Collection<PreparedStatement> createStatements(boolean withKeys) throws SQLException {
    var addBatches = !configuration.getUseLiterals();
    listeners.preRender(context);

    if (subQueryBuilder != null) {
      subQuery = subQueryBuilder.select(values.toArray(new Expression[0])).clone();
      values.clear();
    }

    Map<String, PreparedStatement> stmts = new HashMap<>();

    // add first batch
    var serializer = createSerializer();
    serializer.serializeInsert(
        metadata,
        entity,
        batches.get(0).getColumns(),
        batches.get(0).getValues(),
        batches.get(0).getSubQuery());
    var stmt = prepareStatementAndSetParameters(serializer, withKeys);
    if (addBatches) {
      stmt.addBatch();
    }
    stmts.put(serializer.toString(), stmt);
    context.addSQL(createBindings(metadata, serializer));
    listeners.rendered(context);

    // add other batches
    for (var i = 1; i < batches.size(); i++) {
      var batch = batches.get(i);

      listeners.preRender(context);
      serializer = createSerializer();
      serializer.serializeInsert(
          metadata, entity, batch.getColumns(), batch.getValues(), batch.getSubQuery());
      context.addSQL(createBindings(metadata, serializer));
      listeners.rendered(context);

      stmt = stmts.get(serializer.toString());
      if (stmt == null) {
        stmt = prepareStatementAndSetParameters(serializer, withKeys);
        stmts.put(serializer.toString(), stmt);
      } else {
        setParameters(
            stmt, serializer.getConstants(), serializer.getConstantPaths(), metadata.getParams());
      }
      if (addBatches) {
        stmt.addBatch();
      }
    }

    return stmts.values();
  }

  protected PreparedStatement prepareStatementAndSetParameters(
      SQLSerializer serializer, boolean withKeys) throws SQLException {
    listeners.prePrepare(context);

    queryString = serializer.toString();
    constants = serializer.getConstants();
    logQuery(logger, queryString, constants);
    PreparedStatement stmt;
    if (withKeys) {
      if (entity.getPrimaryKey() != null) {
        var target = new String[entity.getPrimaryKey().getLocalColumns().size()];
        for (var i = 0; i < target.length; i++) {
          Path<?> path = entity.getPrimaryKey().getLocalColumns().get(i);
          var column = ColumnMetadata.getName(path);
          column = configuration.getColumnOverride(entity.getSchemaAndTable(), column);
          target[i] = column;
        }
        stmt = connection().prepareStatement(queryString, target);
      } else {
        stmt = connection().prepareStatement(queryString, Statement.RETURN_GENERATED_KEYS);
      }
    } else {
      stmt = connection().prepareStatement(queryString);
    }
    setParameters(
        stmt, serializer.getConstants(), serializer.getConstantPaths(), metadata.getParams());

    context.addPreparedStatement(stmt);
    listeners.prepared(context);
    return stmt;
  }

  /**
   * Execute the clause and return the generated keys as a ResultSet
   *
   * @return result set with generated keys
   */
  public ResultSet executeWithKeys() {
    context = startContext(connection(), metadata, entity);
    try {
      PreparedStatement stmt = null;
      if (batches.isEmpty()) {
        stmt = createStatement(true);
        listeners.notifyInsert(entity, metadata, columns, values, subQuery);

        listeners.preExecute(context);
        stmt.executeUpdate();
        listeners.executed(context);
      } else if (batchToBulk) {
        stmt = createStatement(true);
        listeners.notifyInserts(entity, metadata, batches);

        listeners.preExecute(context);
        stmt.executeUpdate();
        listeners.executed(context);
      } else {
        var stmts = createStatements(true);
        if (stmts != null && stmts.size() > 1) {
          throw new IllegalStateException(
              "executeWithKeys called with batch statement and multiple SQL strings");
        }
        stmt = stmts.iterator().next();
        listeners.notifyInserts(entity, metadata, batches);

        listeners.preExecute(context);
        stmt.executeBatch();
        listeners.executed(context);
      }

      final Statement stmt2 = stmt;
      var rs = stmt.getGeneratedKeys();
      return new ResultSetAdapter(rs) {
        @Override
        public void close() throws SQLException {
          try {
            super.close();
          } finally {
            stmt2.close();
            reset();
            endContext(context);
          }
        }
      };
    } catch (SQLException e) {
      onException(context, e);
      reset();
      endContext(context);
      throw configuration.translate(queryString, constants, e);
    }
  }

  @Override
  public long execute() {
    context = startContext(connection(), metadata, entity);
    PreparedStatement stmt = null;
    Collection<PreparedStatement> stmts = null;
    try {
      if (batches.isEmpty()) {
        stmt = createStatement(false);
        listeners.notifyInsert(entity, metadata, columns, values, subQuery);

        listeners.preExecute(context);
        var rc = stmt.executeUpdate();
        listeners.executed(context);
        return rc;
      } else if (batchToBulk) {
        stmt = createStatement(false);
        listeners.notifyInserts(entity, metadata, batches);

        listeners.preExecute(context);
        var rc = stmt.executeUpdate();
        listeners.executed(context);
        return rc;
      } else {
        stmts = createStatements(false);
        listeners.notifyInserts(entity, metadata, batches);

        listeners.preExecute(context);
        var rc = executeBatch(stmts);
        listeners.executed(context);
        return rc;
      }
    } catch (SQLException e) {
      onException(context, e);
      throw configuration.translate(queryString, constants, e);
    } finally {
      if (stmt != null) {
        close(stmt);
      }
      if (stmts != null) {
        close(stmts);
      }
      reset();
      endContext(context);
    }
  }

  @Override
  public List<SQLBindings> getSQL() {
    if (batches.isEmpty()) {
      var serializer = createSerializer();
      serializer.serializeInsert(metadata, entity, columns, values, subQuery);
      return Collections.singletonList(createBindings(metadata, serializer));
    } else if (batchToBulk) {
      var serializer = createSerializer();
      serializer.serializeInsert(metadata, entity, batches);
      return Collections.singletonList(createBindings(metadata, serializer));
    } else {
      List<SQLBindings> builder = new ArrayList<>();
      for (SQLInsertBatch batch : batches) {
        var serializer = createSerializer();
        serializer.serializeInsert(
            metadata, entity, batch.getColumns(), batch.getValues(), batch.getSubQuery());
        builder.add(createBindings(metadata, serializer));
      }
      return CollectionUtils.unmodifiableList(builder);
    }
  }

  @Override
  public C select(SubQueryExpression<?> sq) {
    subQuery = sq;
    for (Map.Entry<ParamExpression<?>, Object> entry : sq.getMetadata().getParams().entrySet()) {
      metadata.setParam((ParamExpression) entry.getKey(), entry.getValue());
    }
    return (C) this;
  }

  @Override
  public <T> C set(Path<T> path, T value) {
    columns.add(path);
    if (value instanceof Expression<?>) {
      values.add((Expression<?>) value);
    } else if (value != null) {
      values.add(ConstantImpl.create(value));
    } else {
      values.add(Null.CONSTANT);
    }
    return (C) this;
  }

  @Override
  public <T> C set(Path<T> path, Expression<? extends T> expression) {
    columns.add(path);
    values.add(expression);
    return (C) this;
  }

  @Override
  public <T> C setNull(Path<T> path) {
    columns.add(path);
    values.add(Null.CONSTANT);
    return (C) this;
  }

  @Override
  public C values(Object... v) {
    for (Object value : v) {
      if (value instanceof Expression<?>) {
        values.add((Expression<?>) value);
      } else if (value != null) {
        values.add(ConstantImpl.create(value));
      } else {
        values.add(Null.CONSTANT);
      }
    }
    return (C) this;
  }

  @Override
  public String toString() {
    var serializer = createSerializer();
    if (!batches.isEmpty() && batchToBulk) {
      serializer.serializeInsert(metadata, entity, batches);
    } else {
      serializer.serializeInsert(metadata, entity, columns, values, subQuery);
    }
    return serializer.toString();
  }

  /**
   * Populate the INSERT clause with the properties of the given bean. The properties need to match
   * the fields of the clause's entity instance.
   *
   * @param bean bean to use for population
   * @return the current object
   */
  public C populate(Object bean) {
    return populate(bean, DefaultMapper.DEFAULT);
  }

  /**
   * Populate the INSERT clause with the properties of the given bean using the given Mapper.
   *
   * @param obj object to use for population
   * @param mapper mapper to use
   * @return the current object
   */
  @SuppressWarnings("rawtypes")
  public <T> C populate(T obj, Mapper<T> mapper) {
    var values = mapper.createMap(entity, obj);
    for (Map.Entry<Path<?>, Object> entry : values.entrySet()) {
      set((Path) entry.getKey(), entry.getValue());
    }
    return (C) this;
  }

  @Override
  public boolean isEmpty() {
    return values.isEmpty() && batches.isEmpty();
  }

  @Override
  public int getBatchCount() {
    return batches.size();
  }
}
