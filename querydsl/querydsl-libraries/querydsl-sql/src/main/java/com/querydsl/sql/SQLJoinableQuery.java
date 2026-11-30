package com.querydsl.sql;

import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.SubQueryExpression;
import com.querydsl.core.types.dsl.Expressions;

/**
 * Joins and common table expressions shared by the JDBC and the R2DBC queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface SQLJoinableQuery<Q extends SQLJoinableQuery<Q>> extends FlaggedSQLQuery<Q> {

  /**
   * Defines the source of the query
   *
   * @param arg from
   * @return the current object
   */
  default Q from(Expression<?> arg) {
    return getQueryMixin().from(arg);
  }

  /**
   * Adds a sub query source
   *
   * @param subQuery sub query
   * @param alias alias
   * @return the current object
   */
  @SuppressWarnings({"unchecked", "rawtypes"})
  default Q from(SubQueryExpression<?> subQuery, Path<?> alias) {
    return getQueryMixin().from(ExpressionUtils.as((Expression) subQuery, alias));
  }

  /**
   * Adds a full join to the given target
   *
   * @param o full join target
   * @return the current object
   */
  default Q fullJoin(EntityPath<?> o) {
    return getQueryMixin().fullJoin(o);
  }

  /**
   * Adds a full join to the given target
   *
   * @param <E>
   * @param o full join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q fullJoin(EntityPath<E> o, Path<E> alias) {
    return getQueryMixin().fullJoin(o, alias);
  }

  /**
   * Adds a full join to the given target
   *
   * @param <E>
   * @param key foreign key for join
   * @param entity join target
   * @return the current object
   */
  default <E> Q fullJoin(ForeignKey<E> key, RelationalPath<E> entity) {
    return getQueryMixin().fullJoin(entity).on(key.on(entity));
  }

  /**
   * Adds a full join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q fullJoin(SubQueryExpression<?> o, Path<?> alias) {
    return getQueryMixin().fullJoin(o, alias);
  }

  /**
   * Adds an inner join to the given target
   *
   * @param o
   * @return the current object
   */
  default Q innerJoin(EntityPath<?> o) {
    return getQueryMixin().innerJoin(o);
  }

  /**
   * Adds an inner join to the given target
   *
   * @param <E>
   * @param o inner join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q innerJoin(EntityPath<E> o, Path<E> alias) {
    return getQueryMixin().innerJoin(o, alias);
  }

  /**
   * Adds an inner join to the given target
   *
   * @param <E>
   * @param foreign foreign key to use for join
   * @param entity join target
   * @return the current object
   */
  default <E> Q innerJoin(ForeignKey<E> foreign, RelationalPath<E> entity) {
    return getQueryMixin().innerJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds an inner join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q innerJoin(SubQueryExpression<?> o, Path<?> alias) {
    return getQueryMixin().innerJoin(o, alias);
  }

  /**
   * Adds a join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q join(EntityPath<?> o) {
    return getQueryMixin().join(o);
  }

  /**
   * Adds a join to the given target
   *
   * @param <E>
   * @param o join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q join(EntityPath<E> o, Path<E> alias) {
    return getQueryMixin().join(o, alias);
  }

  /**
   * Adds a join to the given target
   *
   * @param <E>
   * @param foreign foreign key to use for join
   * @param entity join target
   * @return the current object
   */
  default <E> Q join(ForeignKey<E> foreign, RelationalPath<E> entity) {
    return getQueryMixin().join(entity).on(foreign.on(entity));
  }

  /**
   * Adds a join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q join(SubQueryExpression<?> o, Path<?> alias) {
    return getQueryMixin().join(o, alias);
  }

  /**
   * Adds a left join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q leftJoin(EntityPath<?> o) {
    return getQueryMixin().leftJoin(o);
  }

  /**
   * Adds a left join to the given target
   *
   * @param <E>
   * @param o left join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q leftJoin(EntityPath<E> o, Path<E> alias) {
    return getQueryMixin().leftJoin(o, alias);
  }

  /**
   * Adds a left join to the given target
   *
   * @param <E>
   * @param foreign foreign key to use for join
   * @param entity join target
   * @return the current object
   */
  default <E> Q leftJoin(ForeignKey<E> foreign, RelationalPath<E> entity) {
    return getQueryMixin().leftJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds a left join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q leftJoin(SubQueryExpression<?> o, Path<?> alias) {
    return getQueryMixin().leftJoin(o, alias);
  }

  /**
   * Adds a right join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q rightJoin(EntityPath<?> o) {
    return getQueryMixin().rightJoin(o);
  }

  /**
   * Adds a right join to the given target
   *
   * @param <E>
   * @param o right join target
   * @param alias alias
   * @return the current object
   */
  default <E> Q rightJoin(EntityPath<E> o, Path<E> alias) {
    return getQueryMixin().rightJoin(o, alias);
  }

  /**
   * Adds a right join to the given target
   *
   * @param <E>
   * @param foreign foreign key to use for join
   * @param entity join target
   * @return the current object
   */
  default <E> Q rightJoin(ForeignKey<E> foreign, RelationalPath<E> entity) {
    return getQueryMixin().rightJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds a right join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q rightJoin(SubQueryExpression<?> o, Path<?> alias) {
    return getQueryMixin().rightJoin(o, alias);
  }

  /**
   * Defines a filter to the last added join
   *
   * @param condition join condition
   * @return the current object
   */
  default Q on(Predicate condition) {
    return getQueryMixin().on(condition);
  }

  /**
   * Defines a filter to the last added join
   *
   * @param conditions join conditions
   * @return the current object
   */
  default Q on(Predicate... conditions) {
    return getQueryMixin().on(conditions);
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.with(alias, subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param o subquery
   * @return the current object
   */
  default Q with(Path<?> alias, SubQueryExpression<?> o) {
    return with(alias, (Expression<?>) o);
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.with(alias, subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param query subquery
   * @return the current object
   */
  default Q with(Path<?> alias, Expression<?> query) {
    Expression<?> expr =
        ExpressionUtils.operation(alias.getType(), SQLOps.WITH_ALIAS, alias, query);
    return addFlag(new QueryFlag(Position.WITH, expr));
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.with(alias, columns...).as(subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param columns columns to use
   * @return the current object
   */
  default WithBuilder<Q> with(Path<?> alias, Path<?>... columns) {
    Expression<?> columnsCombined = ExpressionUtils.list(Object.class, columns);
    Expression<?> aliasCombined =
        Expressions.operation(alias.getType(), SQLOps.WITH_COLUMNS, alias, columnsCombined);
    return new WithBuilder<>(getQueryMixin(), aliasCombined);
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.withRecursive(alias, subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param o subquery
   * @return the current object
   */
  default Q withRecursive(Path<?> alias, SubQueryExpression<?> o) {
    addFlag(new QueryFlag(Position.WITH, SQLTemplates.RECURSIVE));
    return with(alias, o);
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.withRecursive(alias, subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param query subquery
   * @return the current object
   */
  default Q withRecursive(Path<?> alias, Expression<?> query) {
    addFlag(new QueryFlag(Position.WITH, SQLTemplates.RECURSIVE));
    return with(alias, query);
  }

  /**
   * Adds a common table expression
   *
   * <p>Usage
   *
   * <pre>
   * query.withRecursive(alias, columns...).as(subQuery)
   *      .from(...)
   * </pre>
   *
   * @param alias alias for query
   * @param columns columns to use
   * @return builder for with part
   */
  default WithBuilder<Q> withRecursive(Path<?> alias, Path<?>... columns) {
    addFlag(new QueryFlag(Position.WITH, SQLTemplates.RECURSIVE));
    return with(alias, columns);
  }
}
