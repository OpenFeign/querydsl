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
public interface SQLJoinOps<Q extends SQLJoinOps<Q>> extends SQLQueryFeatures<Q> {

  /**
   * Defines the source of the query
   *
   * @param arg from
   * @return the current object
   */
  default Q from(Expression<?> arg) {
    return queryMixin().from(arg);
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
    return queryMixin().from(ExpressionUtils.as((Expression) subQuery, alias));
  }

  /**
   * Adds a full join to the given target
   *
   * @param o full join target
   * @return the current object
   */
  default Q fullJoin(EntityPath<?> o) {
    return queryMixin().fullJoin(o);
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
    return queryMixin().fullJoin(o, alias);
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
    return queryMixin().fullJoin(entity).on(key.on(entity));
  }

  /**
   * Adds a full join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q fullJoin(SubQueryExpression<?> o, Path<?> alias) {
    return queryMixin().fullJoin(o, alias);
  }

  /**
   * Adds an inner join to the given target
   *
   * @param o
   * @return the current object
   */
  default Q innerJoin(EntityPath<?> o) {
    return queryMixin().innerJoin(o);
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
    return queryMixin().innerJoin(o, alias);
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
    return queryMixin().innerJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds an inner join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q innerJoin(SubQueryExpression<?> o, Path<?> alias) {
    return queryMixin().innerJoin(o, alias);
  }

  /**
   * Adds a join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q join(EntityPath<?> o) {
    return queryMixin().join(o);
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
    return queryMixin().join(o, alias);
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
    return queryMixin().join(entity).on(foreign.on(entity));
  }

  /**
   * Adds a join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q join(SubQueryExpression<?> o, Path<?> alias) {
    return queryMixin().join(o, alias);
  }

  /**
   * Adds a left join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q leftJoin(EntityPath<?> o) {
    return queryMixin().leftJoin(o);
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
    return queryMixin().leftJoin(o, alias);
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
    return queryMixin().leftJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds a left join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q leftJoin(SubQueryExpression<?> o, Path<?> alias) {
    return queryMixin().leftJoin(o, alias);
  }

  /**
   * Adds a right join to the given target
   *
   * @param o join target
   * @return the current object
   */
  default Q rightJoin(EntityPath<?> o) {
    return queryMixin().rightJoin(o);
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
    return queryMixin().rightJoin(o, alias);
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
    return queryMixin().rightJoin(entity).on(foreign.on(entity));
  }

  /**
   * Adds a right join to the given target
   *
   * @param o subquery
   * @param alias alias
   * @return the current object
   */
  default Q rightJoin(SubQueryExpression<?> o, Path<?> alias) {
    return queryMixin().rightJoin(o, alias);
  }

  /**
   * Defines a filter to the last added join
   *
   * @param condition join condition
   * @return the current object
   */
  default Q on(Predicate condition) {
    return queryMixin().on(condition);
  }

  /**
   * Defines a filter to the last added join
   *
   * @param conditions join conditions
   * @return the current object
   */
  default Q on(Predicate... conditions) {
    return queryMixin().on(conditions);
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
    Expression<?> expr = ExpressionUtils.operation(alias.getType(), SQLOps.WITH_ALIAS, alias, o);
    return addFlag(new QueryFlag(Position.WITH, expr));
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
    return new WithBuilder<>(queryMixin(), aliasCombined);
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
