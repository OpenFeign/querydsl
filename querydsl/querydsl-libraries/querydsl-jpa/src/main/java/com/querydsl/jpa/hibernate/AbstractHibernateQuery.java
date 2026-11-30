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
package com.querydsl.jpa.hibernate;

import com.querydsl.core.CloseableIterator;
import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.QueryException;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.QueryModifiers;
import com.querydsl.core.QueryResults;
import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.FactoryExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.SubQueryExpression;
import com.querydsl.jpa.FactoryExpressionTransformer;
import com.querydsl.jpa.HQLTemplates;
import com.querydsl.jpa.JPAQueryBase;
import com.querydsl.jpa.JPAQueryMixin;
import com.querydsl.jpa.JPQLTemplates;
import com.querydsl.jpa.ScrollableResultsIterator;
import jakarta.persistence.QueryFlushMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.hibernate.FlushMode;
import org.hibernate.LockMode;
import org.hibernate.ScrollMode;
import org.hibernate.ScrollableResults;
import org.hibernate.Session;
import org.hibernate.StatelessSession;
import org.hibernate.query.SelectionQuery;
import org.jetbrains.annotations.Nullable;

/**
 * Abstract base class for Hibernate API based implementations of the JPQL interface
 *
 * @param <T> result type
 * @param <Q> concrete subtype
 * @author tiwe
 */
@Deprecated
public abstract class AbstractHibernateQuery<T, Q extends AbstractHibernateQuery<T, Q>>
    extends JPAQueryBase<T, Q> {

  private static final Logger logger = Logger.getLogger(HibernateQuery.class.getName());

  @Nullable protected Boolean cacheable, readOnly;
  @Nullable protected String cacheRegion, comment;

  protected int fetchSize = 0;

  @Nullable protected LockMode lockMode;

  @Nullable protected FlushMode flushMode;

  private final SessionHolder session;

  protected int timeout = 0;

  public AbstractHibernateQuery(Session session) {
    this(new DefaultSessionHolder(session), HQLTemplates.DEFAULT, new DefaultQueryMetadata());
  }

  public AbstractHibernateQuery(
      SessionHolder session, JPQLTemplates patterns, QueryMetadata metadata) {
    super(metadata, patterns);
    this.session = session;
  }

  /**
   * {@inheritDoc}
   *
   * <p>Queries with multiple group by elements, a having clause or a distinct {@link
   * FactoryExpression} projection are counted through a subquery in the from clause, or in memory
   * through the size of {@link #fetch()} with templates that do not support it.
   */
  @Override
  public long fetchCount() {
    var modifiers = getMetadata().getModifiers();
    try {
      if (isCountedInMemory()) {
        logger.warning(
            """
            Fetchable#fetchCount() was computed in memory! See the Javadoc for\
             AbstractHibernateQuery#fetchCount for more details.\
            """);
        return createQuery(null, false).list().size();
      }

      var query = createQuery(modifiers, true);
      var rv = (Number) query.uniqueResult();
      if (rv != null) {
        return rv.longValue();
      } else {
        throw new QueryException("Query returned null");
      }
    } finally {
      reset();
    }
  }

  public Q with(Path<?> alias, SubQueryExpression<?> query) {
    return with(alias, null, query);
  }

  public Q withMaterializedHint(Path<?> alias, SubQueryExpression<?> query) {
    return with(alias, true, query);
  }

  public Q withNotMaterializedHint(Path<?> alias, SubQueryExpression<?> query) {
    return with(alias, false, query);
  }

  public Q with(Path<?> alias, Boolean materialized, SubQueryExpression<?> query) {
    Expression<?> expr =
        ExpressionUtils.operation(
            alias.getType(),
            HQLOps.WITH,
            alias,
            materialized != null ? ConstantImpl.create(materialized) : null,
            query);
    return queryMixin.addFlag(new QueryFlag(QueryFlag.Position.WITH, expr));
  }

  /**
   * Expose the original Hibernate query for the given projection
   *
   * @return query
   */
  public SelectionQuery createQuery() {
    return createQuery(getMetadata().getModifiers(), false);
  }

  private SelectionQuery createQuery(@Nullable QueryModifiers modifiers, boolean forCount) {
    var serializer = serialize(forCount);
    var queryString = serializer.toString();
    logQuery(queryString);
    SelectionQuery query = session.createQuery(queryString).asSelectionQuery();
    HibernateUtil.setConstants(query, serializer.getConstants(), getMetadata().getParams());
    if (fetchSize > 0) {
      query.setFetchSize(fetchSize);
    }
    if (timeout > 0) {
      query.setTimeout(timeout);
    }
    if (cacheable != null) {
      query.setCacheable(cacheable);
    }
    if (cacheRegion != null) {
      query.setCacheRegion(cacheRegion);
    }
    if (comment != null) {
      query.setComment(comment);
    }
    if (readOnly != null) {
      query.setReadOnly(readOnly);
    }
    if (lockMode != null) {
      query.setHibernateLockMode(lockMode);
    }
    if (flushMode != null) {
      query.setQueryFlushMode(toQueryFlushMode(flushMode));
    }

    if (modifiers != null && modifiers.isRestricting()) {
      Integer limit = modifiers.getLimitAsInteger();
      Integer offset = modifiers.getOffsetAsInteger();
      if (limit != null) {
        query.setMaxResults(limit);
      }
      if (offset != null) {
        query.setFirstResult(offset);
      }
    }

    // set transformer, if necessary
    Expression<?> projection = getMetadata().getProjection();
    if (!forCount && projection instanceof FactoryExpression) {
      query.setTupleTransformer(
          new FactoryExpressionTransformer((FactoryExpression<?>) projection));
    }
    return query;
  }

  private static QueryFlushMode toQueryFlushMode(FlushMode flushMode) {
    return switch (flushMode) {
      case ALWAYS -> QueryFlushMode.FLUSH;
      case MANUAL, COMMIT -> QueryFlushMode.NO_FLUSH;
      case AUTO -> QueryFlushMode.DEFAULT;
    };
  }

  /**
   * Return the query results as an {@code Iterator}. If the query contains multiple results pre
   * row, the results are returned in an instance of {@code Object[]}.<br>
   * <br>
   * Entities returned as results are initialized on demand. The first SQL query returns identifiers
   * only.<br>
   */
  @Override
  public CloseableIterator<T> iterate() {
    try {
      var query = createQuery();
      var results = query.getResultList();
      return new ScrollableResultsIterator<T>(results);
    } finally {
      reset();
    }
  }

  @Override
  public Stream<T> stream() {
    try {
      var query = createQuery();
      return query.getResultStream();
    } finally {
      reset();
    }
  }

  @Override
  @SuppressWarnings("unchecked")
  public List<T> fetch() {
    try {
      List<T> results = createQuery().list();
      if (hasFetchJoin()) {
        results = new ArrayList<>(new LinkedHashSet<>(results));
      }
      return results;
    } finally {
      reset();
    }
  }

  /**
   * {@inheritDoc}
   *
   * <p>Queries with multiple group by elements, a having clause or a distinct {@link
   * FactoryExpression} projection are counted through a subquery in the from clause, or in memory
   * through the size of {@link #fetch()} with templates that do not support it.
   */
  @Override
  public QueryResults<T> fetchResults() {
    try {
      var modifiers = getMetadata().getModifiers();
      if (isCountedInMemory()) {
        logger.warning(
            """
            Fetchable#fetchResults() was computed in memory! See the Javadoc for\
             AbstractHibernateQuery#fetchResults for more details.\
            """);
        @SuppressWarnings("unchecked")
        List<T> resultList = createQuery(null, false).list();
        return pageInMemory(resultList);
      }

      var countQuery = createQuery(null, true);
      long total = ((Number) countQuery.uniqueResult()).longValue();

      if (total > 0) {
        var query = createQuery(modifiers, false);
        @SuppressWarnings("unchecked")
        List<T> list = query.list();
        if (hasFetchJoin()) {
          list = new ArrayList<>(new LinkedHashSet<>(list));
        }
        return new QueryResults<>(list, modifiers, total);
      } else {
        return QueryResults.emptyResults();
      }
    } finally {
      reset();
    }
  }

  /**
   * Check if any join in this query has a fetch join flag.
   *
   * @return true if at least one join uses fetchJoin
   */
  private boolean hasFetchJoin() {
    return getMetadata().getJoins().stream()
        .anyMatch(join -> join.getFlags().contains(JPAQueryMixin.FETCH));
  }

  protected void logQuery(String queryString) {
    if (logger.isLoggable(Level.FINE)) {
      var normalizedQuery = queryString.replace('\n', ' ');
      logger.fine(normalizedQuery);
    }
  }

  @Override
  protected void reset() {}

  /**
   * Return the query results as {@code ScrollableResults}. The scrollability of the returned
   * results depends upon JDBC driver support for scrollable {@code ResultSet}s.<br>
   *
   * @param mode scroll mode
   * @return scrollable results
   */
  public ScrollableResults scroll(ScrollMode mode) {
    try {
      return createQuery().scroll(mode);
    } finally {
      reset();
    }
  }

  /**
   * Enable caching of this query result set.
   *
   * @param cacheable Should the query results be cacheable?
   */
  @SuppressWarnings("unchecked")
  public Q setCacheable(boolean cacheable) {
    this.cacheable = cacheable;
    return (Q) this;
  }

  /**
   * Set the name of the cache region.
   *
   * @param cacheRegion the name of a query cache region, or {@code null} for the default query
   *     cache
   */
  @SuppressWarnings("unchecked")
  public Q setCacheRegion(String cacheRegion) {
    this.cacheRegion = cacheRegion;
    return (Q) this;
  }

  /**
   * Add a comment to the generated SQL.
   *
   * @param comment comment
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setComment(String comment) {
    this.comment = comment;
    return (Q) this;
  }

  /**
   * Set a fetchJoin size for the underlying JDBC query.
   *
   * @param fetchSize the fetchJoin size
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setFetchSize(int fetchSize) {
    this.fetchSize = fetchSize;
    return (Q) this;
  }

  /**
   * Set the lock mode for the given path.
   *
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setLockMode(Path<?> path, LockMode lockMode) {
    if (this.lockMode != null && this.lockMode != lockMode) {
      throw new UnsupportedOperationException(
          "Hibernate ORM 8 applies one lock mode per query, got "
              + this.lockMode
              + " and "
              + lockMode);
    }
    this.lockMode = lockMode;
    return (Q) this;
  }

  /**
   * Override the current session flush mode, just for this query.
   *
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setFlushMode(FlushMode flushMode) {
    this.flushMode = flushMode;
    return (Q) this;
  }

  /**
   * Entities retrieved by this query will be loaded in a read-only mode where Hibernate will never
   * dirty-check them or make changes persistent.
   *
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setReadOnly(boolean readOnly) {
    this.readOnly = readOnly;
    return (Q) this;
  }

  /**
   * Set a timeout for the underlying JDBC query.
   *
   * @param timeout the timeout in seconds
   * @return the current object
   */
  @SuppressWarnings("unchecked")
  public Q setTimeout(int timeout) {
    this.timeout = timeout;
    return (Q) this;
  }

  @SuppressWarnings("unchecked")
  @Override
  public T fetchOne() throws NonUniqueResultException {
    try {
      var modifiers = getMetadata().getModifiers();
      var query = createQuery(modifiers, false);
      if (hasFetchJoin()) {
        List<T> results = query.list();
        results = new ArrayList<>(new LinkedHashSet<>(results));
        if (results.isEmpty()) {
          return null;
        } else if (results.size() == 1) {
          return results.get(0);
        } else {
          throw new NonUniqueResultException();
        }
      }
      try {
        return (T) query.uniqueResult();
      } catch (org.hibernate.NonUniqueResultException e) {
        throw new NonUniqueResultException(e);
      }
    } finally {
      reset();
    }
  }

  @Override
  protected HQLSerializer createSerializer() {
    return new HQLSerializer(getTemplates());
  }

  protected void clone(Q query) {
    cacheable = query.cacheable;
    cacheRegion = query.cacheRegion;
    fetchSize = query.fetchSize;
    flushMode = query.flushMode;
    lockMode = query.lockMode;
    readOnly = query.readOnly;
    timeout = query.timeout;
  }

  protected abstract Q clone(SessionHolder sessionHolder);

  /**
   * Clone the state of this query to a new instance with the given Session
   *
   * @param session session
   * @return cloned query
   */
  public Q clone(Session session) {
    return this.clone(new DefaultSessionHolder(session));
  }

  /**
   * Clone the state of this query to a new instance with the given StatelessSession
   *
   * @param session session
   * @return cloned query
   */
  public Q clone(StatelessSession session) {
    return this.clone(new StatelessSessionHolder(session));
  }

  /**
   * Clone the state of this query to a new instance
   *
   * @return closed query
   */
  @Override
  public Q clone() {
    return this.clone(this.session);
  }
}
