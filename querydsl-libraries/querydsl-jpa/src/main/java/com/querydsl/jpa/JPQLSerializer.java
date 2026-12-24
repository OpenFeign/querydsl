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
package com.querydsl.jpa;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.JoinExpression;
import com.querydsl.core.JoinType;
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.QueryModifiers;
import com.querydsl.core.support.SerializerBase;
import com.querydsl.core.types.*;
import com.querydsl.core.types.dsl.BeanPath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.core.types.dsl.PathBuilderValidator;
import com.querydsl.core.util.MathUtils;
import com.querydsl.core.util.ReflectionUtils;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.metamodel.Attribute;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.Metamodel;
import jakarta.persistence.metamodel.SingularAttribute;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/**
 * {@code JPQLSerializer} serializes Querydsl expressions into JPQL syntax.
 *
 * @author tiwe
 */
public class JPQLSerializer extends SerializerBase<JPQLSerializer> {

  private static final Set<? extends Operator> NUMERIC =
      Collections.unmodifiableSet(
          EnumSet.of(
              Ops.ADD, Ops.SUB, Ops.MULT, Ops.DIV, Ops.LT, Ops.LOE, Ops.GT, Ops.GOE, Ops.BETWEEN));

  private static final Set<? extends Operator> CASE_OPS =
      Collections.unmodifiableSet(EnumSet.of(Ops.CASE_WHEN, Ops.CASE_ELSE));

  private static final String COMMA = ", ";

  private static final String DELETE = "delete from ";

  private static final String FROM = "from ";

  private static final String GROUP_BY = "\ngroup by ";

  private static final String HAVING = "\nhaving ";

  private static final String ORDER_BY = "\norder by ";

  private static final String LIMIT = "\nlimit ";

  private static final String OFFSET = "\noffset ";

  private static final String SELECT = "select ";

  private static final String SELECT_COUNT = "select count(";

  private static final String SELECT_COUNT_DISTINCT = "select count(distinct ";

  private static final String SELECT_COUNT_FROM = "select count(*)\nfrom (";

  private static final String COUNTED_ROWS = ") counted_rows";

  private static final String COUNTED_COLUMN = " as counted_column";

  private static final String SELECT_DISTINCT = "select distinct ";

  private static final String SET = "\nset ";

  private static final String UPDATE = "update ";

  private static final String INSERT = "insert into ";

  private static final String VALUES = "\nvalues ";

  private static final String WHERE = "\nwhere ";

  private static final String WITH = " with ";

  private static final String ON = " on ";

  private static final Map<JoinType, String> joinTypes = new EnumMap<>(JoinType.class);

  private final JPQLTemplates templates;

  private final EntityManager entityManager;

  private boolean inProjection = false;

  private boolean inCaseOperation = false;

  static {
    joinTypes.put(JoinType.DEFAULT, COMMA);
    joinTypes.put(JoinType.FULLJOIN, "\n  full join ");
    joinTypes.put(JoinType.INNERJOIN, "\n  inner join ");
    joinTypes.put(JoinType.JOIN, "\n  inner join ");
    joinTypes.put(JoinType.LEFTJOIN, "\n  left join ");
    joinTypes.put(JoinType.RIGHTJOIN, "\n  right join ");
  }

  private boolean wrapElements = false;

  public JPQLSerializer(JPQLTemplates templates) {
    this(templates, null);
  }

  public JPQLSerializer(JPQLTemplates templates, EntityManager em) {
    super(templates);
    this.templates = templates;
    this.entityManager = em;
  }

  private String getEntityName(Class<?> clazz) {
    final var entityAnnotation = clazz.getAnnotation(Entity.class);
    if (entityAnnotation != null && entityAnnotation.name().length() > 0) {
      return entityAnnotation.name();
    } else if (clazz.getPackage() != null && clazz.getPackage().getName().length() > 0) {
      var pn = clazz.getPackage().getName();
      return clazz.getName().substring(pn.length() + 1);
    } else {
      return clazz.getName();
    }
  }

  protected void handleJoinTarget(JoinExpression je) {
    // type specifier
    if (je.getTarget() instanceof EntityPath<?>) {
      final EntityPath<?> pe = (EntityPath<?>) je.getTarget();
      if (pe.getMetadata().isRoot()) {
        append(getEntityName(pe.getType()));
        append(" ");
      }
      handle(je.getTarget());
    } else if (je.getTarget() instanceof Operation) {
      Operation<?> op = (Operation) je.getTarget();
      if (op.getOperator() == Ops.ALIAS) {
        var treat = false;
        if (Collection.class.isAssignableFrom(op.getArg(0).getType())) {
          if (op.getArg(0) instanceof CollectionExpression) {
            Class<?> par = ((CollectionExpression) op.getArg(0)).getParameter(0);
            treat = !par.equals(op.getArg(1).getType());
          }
        } else if (Map.class.isAssignableFrom(op.getArg(0).getType())) {
          if (op.getArg(0) instanceof MapExpression) {
            Class<?> par = ((MapExpression) op.getArg(0)).getParameter(1);
            treat = !par.equals(op.getArg(1).getType());
          }
        } else {
          treat = !op.getArg(0).getType().equals(op.getArg(1).getType());
        }
        if (treat) {
          Expression<?> entityName = ConstantImpl.create(getEntityName(op.getArg(1).getType()));
          Expression<?> t =
              ExpressionUtils.operation(op.getType(), JPQLOps.TREAT, op.getArg(0), entityName);
          op = ExpressionUtils.operation(op.getType(), Ops.ALIAS, t, op.getArg(1));
        }
      }
      handle(op);
    } else {
      handle(je.getTarget());
    }
  }

  public void serialize(QueryMetadata metadata, boolean forCountRow, @Nullable String projection) {
    final Expression<?> select = metadata.getProjection();
    final List<JoinExpression> joins = metadata.getJoins();
    final Predicate where = metadata.getWhere();
    final List<? extends Expression<?>> groupBy = metadata.getGroupBy();
    final Predicate having = metadata.getHaving();
    final List<OrderSpecifier<?>> orderBy = metadata.getOrderBy();

    final var countStrategy = forCountRow && projection == null ? getCountStrategy(metadata) : null;
    final var countFromSubQuery = countStrategy == CountStrategy.SUBQUERY;

    // select
    var inProjectionOrig = inProjection;
    inProjection = true;
    if (projection != null) {
      append(SELECT).append(projection).append("\n");

    } else if (countFromSubQuery) {
      append(SELECT_COUNT_FROM).append(metadata.isDistinct() ? SELECT_DISTINCT : SELECT);
      serializeAliasedColumns(getCountedColumns(metadata));
      append("\n");

    } else if (forCountRow) {
      var distinct = groupBy.size() == 1 || metadata.isDistinct();
      switch (countStrategy) {
        case DISTINCT_GROUP_BY -> {
          append(SELECT_COUNT_DISTINCT);
          handle(", ", groupBy);
          append(")\n");
        }
        case THROUGH_ROOT -> serializeCountThroughRoot(metadata, distinct);
        default ->
            append(distinct ? SELECT_COUNT_DISTINCT : SELECT_COUNT)
                .handle(getCountArgument(metadata))
                .append(")\n");
      }

    } else if (select != null || !joins.isEmpty()) {
      if (!metadata.isDistinct()) {
        append(SELECT);
      } else {
        append(SELECT_DISTINCT);
      }
      handle(select != null ? select : getRoot(metadata));
      append("\n");
    }
    inProjection = inProjectionOrig;

    // from
    if (!joins.isEmpty()) {
      append(FROM);
      serializeSources(forCountRow, joins);
    }

    // where
    if (where != null) {
      append(WHERE).handle(where);
    }

    // group by
    if (!groupBy.isEmpty() && (!forCountRow || countFromSubQuery)) {
      append(GROUP_BY).handle(COMMA, groupBy);
    }

    // having
    if (having != null) {
      append(HAVING).handle(having);
    }

    // order by
    if (!orderBy.isEmpty() && !forCountRow) {
      append(ORDER_BY);
      var first = true;
      for (final OrderSpecifier<?> os : orderBy) {
        if (!first) {
          append(COMMA);
        }
        handle(os.getTarget());
        append(os.getOrder() == Order.ASC ? " asc" : " desc");
        if (os.getNullHandling() == OrderSpecifier.NullHandling.NullsFirst) {
          append(" nulls first");
        } else if (os.getNullHandling() == OrderSpecifier.NullHandling.NullsLast) {
          append(" nulls last");
        }
        first = false;
      }
    }

    if (countFromSubQuery) {
      append(COUNTED_ROWS);
    }
  }

  /**
   * Check if the query rows can only be counted from the selected rows
   *
   * <p>JPQL can not count distinct tuples, and multiple group by elements or a having clause leave
   * rows out of the count of the query root.
   */
  static boolean isCountedOverSelectedRows(QueryMetadata metadata) {
    return metadata.getGroupBy().size() > 1
        || metadata.getHaving() != null
        || (metadata.isDistinct() && metadata.getProjection() instanceof FactoryExpression);
  }

  public static boolean isCountedInMemory(JPQLTemplates templates, QueryMetadata metadata) {
    return !templates.isCountFromSubQuerySupported() && isCountedOverSelectedRows(metadata);
  }

  private enum CountStrategy {
    SUBQUERY,
    DISTINCT_GROUP_BY,
    THROUGH_ROOT,
    PLAIN
  }

  private CountStrategy getCountStrategy(QueryMetadata metadata) {
    var countArgument = getCountArgument(metadata);
    var rootInEveryRow = isRootInEveryRow(metadata);
    var countedThroughRoot =
        rootInEveryRow
            && (isScalarPropertyOfAlias(countArgument)
                || isEntityAliasOtherThanRoot(metadata, countArgument));
    var countedExactly =
        countedThroughRoot || (rootInEveryRow && countArgument.equals(getRoot(metadata)));
    if (templates.isCountFromSubQuerySupported()
        && !metadata.getJoins().isEmpty()
        && (isCountedOverSelectedRows(metadata) || !countedExactly)) {
      return CountStrategy.SUBQUERY;
    }
    if (metadata.getGroupBy().size() > 1) {
      return CountStrategy.DISTINCT_GROUP_BY;
    }
    return countedThroughRoot ? CountStrategy.THROUGH_ROOT : CountStrategy.PLAIN;
  }

  @Nullable
  private static Expression<?> getCountArgument(QueryMetadata metadata) {
    if (metadata.getGroupBy().size() == 1) {
      return metadata.getGroupBy().get(0);
    }
    var select = metadata.getProjection();
    if (metadata.getJoins().isEmpty()
        || (select != null && !(select instanceof FactoryExpression))) {
      return select;
    }
    return getRoot(metadata);
  }

  private static Expression<?> getRoot(QueryMetadata metadata) {
    return metadata.getJoins().get(0).getTarget();
  }

  private static List<Expression<?>> getCountedColumns(QueryMetadata metadata) {
    List<Expression<?>> columns = new ArrayList<>();
    if (!metadata.getGroupBy().isEmpty() && !metadata.isDistinct()) {
      columns.addAll(metadata.getGroupBy());
    } else {
      var select = metadata.getProjection();
      collectColumns(select != null ? select : getRoot(metadata), columns);
    }
    return columns;
  }

  /** Hibernate requires an alias for every select item of a subquery in the from clause */
  private void serializeAliasedColumns(List<Expression<?>> columns) {
    for (var i = 0; i < columns.size(); i++) {
      if (i > 0) {
        append(COMMA);
      }
      handle(columns.get(i));
      if (!(columns.get(i) instanceof Operation<?> op && op.getOperator() == Ops.ALIAS)) {
        append(COUNTED_COLUMN).append(String.valueOf(i + 1));
      }
    }
  }

  private static void collectColumns(Expression<?> projection, List<Expression<?>> columns) {
    if (projection instanceof FactoryExpression<?> factory) {
      factory.getArgs().forEach(arg -> collectColumns(arg, columns));
    } else {
      columns.add(projection);
    }
  }

  public void serializeForDelete(QueryMetadata md) {
    append(DELETE);
    handleJoinTarget(md.getJoins().get(0));
    if (md.getWhere() != null) {
      append(WHERE).handle(md.getWhere());
    }
  }

  private static String relativePathString(Expression<?> root, Path<?> path) {
    var pathString = new StringBuilder(path.getMetadata().getName().length());
    while (path.getMetadata().getParent() != null && !path.equals(root)) {
      if (pathString.length() > 0) {
        pathString.insert(0, '.');
      }
      var name = path.getMetadata().getName();
      PathBuilderValidator.DEFAULT.validate(path.getType(), name, path.getType());
      pathString.insert(0, name);
      path = path.getMetadata().getParent();
    }
    return pathString.toString();
  }

  public void serializeForInsert(
      QueryMetadata md,
      Collection<Path<?>> columns,
      List<Object> values,
      SubQueryExpression<?> query,
      Map<Path<?>, Expression<?>> inserts) {
    append(INSERT);
    final var root = md.getJoins().get(0);
    append(getEntityName(root.getTarget().getType()));
    append(" (");
    var first = true;
    for (Path<?> path : columns) {
      if (!first) {
        append(", ");
      }

      append(relativePathString(root.getTarget(), path));
      first = false;
    }
    append(")\n");

    if (values != null && values.size() > 0) {
      append(VALUES);
      append(" (");
      first = true;
      for (Object value : values) {
        if (!first) {
          append(", ");
        }
        handle(value);
        first = false;
      }
      append(")");
    } else if (inserts != null && !inserts.isEmpty()) {
      append(VALUES);
      append(" (");
      first = true;
      for (Map.Entry<Path<?>, Expression<?>> entry : inserts.entrySet()) {
        if (!first) {
          append(", ");
        }
        handle(entry.getValue());
        first = false;
      }
      append(")");
    } else {
      serialize(query.getMetadata(), false, null);
    }
  }

  public void serializeForUpdate(QueryMetadata md, Map<Path<?>, Expression<?>> updates) {
    append(UPDATE);
    handleJoinTarget(md.getJoins().get(0));
    append(SET);
    var first = true;
    for (Map.Entry<Path<?>, Expression<?>> entry : updates.entrySet()) {
      if (!first) {
        append(", ");
      }
      handle(entry.getKey());
      append(" = ");
      handle(entry.getValue());
      first = false;
    }
    if (md.getWhere() != null) {
      append(WHERE).handle(md.getWhere());
    }
  }

  private void serializeCountThroughRoot(QueryMetadata metadata, boolean distinct) {
    // Count skips nulls, so the rows of a join alias or a scalar property of an alias are counted
    // through the root, and the count of distinct values gets one extra for the null value.
    var counted = getCountArgument(metadata);
    var root = getRoot(metadata);
    if (!distinct) {
      append(SELECT_COUNT).handle(root).append(")\n");
      return;
    }
    append(SELECT_COUNT_DISTINCT).handle(counted).append(")");
    append(" + case when count(").handle(counted).append(") < count(").handle(root);
    append(") then 1 else 0 end\n");
  }

  /**
   * Check if count over the query root gives the number of rows of the query
   *
   * <p>A right or full join leaves the root null in some rows, and the alias of a common table
   * expression can not be counted.
   */
  private static boolean isRootInEveryRow(QueryMetadata metadata) {
    var joins = metadata.getJoins();
    if (joins.isEmpty()) {
      return false;
    }
    var root = getRoot(metadata);
    var rootMadeNullable =
        joins.stream()
            .map(JoinExpression::getType)
            .anyMatch(type -> type == JoinType.RIGHTJOIN || type == JoinType.FULLJOIN);
    var rootFromWithClause =
        metadata.getFlags().stream()
            .filter(flag -> flag.getPosition() == QueryFlag.Position.WITH)
            .anyMatch(flag ->
                flag.getFlag() instanceof Operation<?> with
                    && !with.getArgs().isEmpty()
                    && root.equals(with.getArg(0)));
    return root instanceof EntityPath<?> && !rootMadeNullable && !rootFromWithClause;
  }

  /** Check if the expression is a scalar property of the query root or of a join alias */
  private static boolean isScalarPropertyOfAlias(@Nullable Expression<?> expression) {
    return isScalarProperty(expression)
        && ((Path<?>) expression).getMetadata().getParent().getMetadata().isRoot();
  }

  private static boolean isEntityAliasOtherThanRoot(
      QueryMetadata metadata, @Nullable Expression<?> expression) {
    return expression instanceof EntityPath<?> path
        && path.getMetadata().isRoot()
        && !path.equals(getRoot(metadata));
  }

  private static boolean isScalarProperty(@Nullable Expression<?> expression) {
    if (!(expression instanceof Path<?> path)
        || (path instanceof BeanPath<?> && !(path instanceof PathBuilder<?>))) {
      return false;
    }
    return path.getMetadata().getPathType() == PathType.PROPERTY
        && isScalarType(getDeclaredPropertyType(path));
  }

  private static Class<?> getDeclaredPropertyType(Path<?> path) {
    if (path.getType() != Object.class) {
      return path.getType();
    }
    var parentType = path.getMetadata().getParent().getType();
    var name = path.getMetadata().getName();
    var field = ReflectionUtils.getFieldOrNull(parentType, name);
    if (field != null) {
      return field.getType();
    }
    var getter = ReflectionUtils.getGetterOrNull(parentType, name);
    return getter != null ? getter.getReturnType() : Object.class;
  }

  /**
   * Check if a path of the type is known to be scalar.
   *
   * <p>Paths that point to an entity, a collection or a map join their target implicitly. An
   * embeddable is not a single column. {@code Object} and interface types do not show if the path
   * is an association.
   */
  private static boolean isScalarType(Class<?> type) {
    return type != Object.class
        && !type.isInterface()
        && !type.isAnnotationPresent(Entity.class)
        && !type.isAnnotationPresent(Embeddable.class)
        && !Collection.class.isAssignableFrom(type)
        && !Map.class.isAssignableFrom(type);
  }

  private void serializeSources(boolean forCountRow, List<JoinExpression> joins) {
    for (var i = 0; i < joins.size(); i++) {
      final var je = joins.get(i);
      if (i > 0) {
        append(joinTypes.get(je.getType()));
      }
      if (je.hasFlag(JPAQueryMixin.FETCH) && !forCountRow) {
        handle(JPAQueryMixin.FETCH);
      }
      handleJoinTarget(je);
      if (je.getCondition() != null) {
        append(templates.isWithForOn() ? WITH : ON);
        handle(je.getCondition());
      }
    }
  }

  @Override
  public void visitConstant(Object constant) {
    if (inCaseOperation && constant instanceof Enum) {
      visitLiteral(constant);
      return;
    }
    if (inCaseOperation && templates.isCaseWithLiterals()) {
      if (constant instanceof Collection<?> collection) {
        append("(");
        var first = true;
        for (Object o : collection) {
          if (!first) {
            append(", ");
          }
          visitLiteral(o);
          first = false;
        }
        append(")");
      } else {
        visitLiteral(constant);
      }
    } else {
      var wrap = templates.wrapConstant(constant);
      if (wrap) {
        append("(");
      }
      super.visitConstant(constant);
      if (wrap) {
        append(")");
      }
    }
  }

  public void visitLiteral(Object constant) {
    append(templates.asLiteral(constant));
  }

  @Override
  protected void serializeConstant(int parameterIndex, String constantLabel) {
    append("?");
    append(Integer.toString(parameterIndex));
  }

  @Override
  public Void visit(SubQueryExpression<?> query, Void context) {
    QueryMetadata metadata = query.getMetadata();
    QueryModifiers modifiers = metadata.getModifiers();

    append("(");
    serialize(metadata, false, null);

    if (modifiers != null
        && modifiers.isRestricting()
        && templates.isSubQueryModifiersSupported()) {
      if (modifiers.getLimit() != null) {
        append(LIMIT).handle(modifiers.getLimitAsInteger());
      }
      if (modifiers.getOffset() != null) {
        append(OFFSET).handle(modifiers.getOffsetAsInteger());
      }
    }

    append(")");
    return null;
  }

  @Override
  public Void visit(Path<?> expr, Void context) {
    var pathType = expr.getMetadata().getPathType();
    if (pathType == PathType.PROPERTY || pathType == PathType.VARIABLE) {
      PathBuilderValidator.DEFAULT.validate(
          expr.getType(), expr.getMetadata().getName(), expr.getType());
    }
    // only wrap a PathCollection, if it the pathType is PROPERTY
    var wrap =
        wrapElements
            && (Collection.class.isAssignableFrom(expr.getType())
                || Map.class.isAssignableFrom(expr.getType()))
            && expr.getMetadata().getPathType().equals(PathType.PROPERTY);
    if (wrap) {
      append("elements(");
    }
    super.visit(expr, context);
    if (wrap) {
      append(")");
    }
    return null;
  }

  @Override
  @SuppressWarnings("unchecked")
  protected void visitOperation(
      Class<?> type, Operator operator, List<? extends Expression<?>> args) {
    var oldInCaseOperation = inCaseOperation;
    inCaseOperation = CASE_OPS.contains(operator);
    var oldWrapElements = wrapElements;
    wrapElements = templates.wrapElements(operator);

    if (operator == Ops.EQ
        && args.get(1) instanceof Operation
        && ((Operation) args.get(1)).getOperator() == Ops.QuantOps.ANY) {
      args = Arrays.<Expression<?>>asList(args.get(0), ((Operation) args.get(1)).getArg(0));
      visitOperation(type, Ops.IN, args);

    } else if (args.size() == 2 && isQuantifiedCollectionPath(args.get(1))) {
      // JPQL accepts ALL / ANY only before a subquery, so select the elements in one
      var quantified = (Operation<?>) args.get(1);
      args = Arrays.asList(args.get(0), quantifiedSubQuery(quantified));
      super.visitOperation(type, operator, args);

    } else if (operator == Ops.IN || operator == Ops.NOT_IN) {
      if (args.get(1) instanceof Path) {
        visitAnyInPath(type, operator, args);
      } else if (args.get(1) instanceof Constant<?> constant
          && constant.getConstant() instanceof Collection<?> collection
          && collection.isEmpty()) {
        super.visitOperation(
            type,
            operator == Ops.IN ? Ops.EQ : Ops.NE,
            Arrays.asList(Expressions.ONE, Expressions.TWO));
      } else if (args.get(0) instanceof Path && args.get(1) instanceof Constant<?>) {
        visitPathInCollection(type, operator, args);
      } else {
        super.visitOperation(type, operator, args);
      }

    } else if (operator == Ops.NUMCAST) {
      visitNumCast(args);

    } else if (operator == Ops.EXISTS && args.get(0) instanceof SubQueryExpression) {
      final var subQuery = (SubQueryExpression) args.get(0);
      append("exists (");
      serialize(subQuery.getMetadata(), false, templates.getExistsProjection());
      append(")");

    } else if (operator == Ops.MATCHES || operator == Ops.MATCHES_IC) {
      super.visitOperation(
          type,
          Ops.LIKE,
          Arrays.asList(
              args.get(0), ExpressionUtils.regexToLike((Expression<String>) args.get(1))));

    } else if (operator == Ops.LIKE && args.get(1) instanceof Constant<?>) {
      final var escape = String.valueOf(templates.getEscapeChar());
      final var escaped = args.get(1).toString().replace(escape, escape + escape);
      super.visitOperation(
          String.class, Ops.LIKE, Arrays.asList(args.get(0), ConstantImpl.create(escaped)));

    } else if (NUMERIC.contains(operator)) {
      super.visitOperation(type, operator, normalizeNumericArgs(args));

    } else if (operator == Ops.ALIAS) {
      if (args.get(1) instanceof Path && !((Path<?>) args.get(1)).getMetadata().isRoot()) {
        Path<?> path = (Path<?>) args.get(1);
        args =
            Arrays.asList(
                args.get(0), ExpressionUtils.path(path.getType(), path.getMetadata().getName()));
      }
      super.visitOperation(type, operator, args);

    } else {
      try {
        super.visitOperation(type, operator, args);
      } catch (IllegalArgumentException e) {
        if (operator.getClass().getName().endsWith("SQLOps")) {
          throw new IllegalArgumentException(
              String.format(
                  """
                  SQL Expressions like %s are not supported in JPQL - the query language for JPA.\
                   SQLExpressions.* can only be used in JPQL queries when these functions\
                   are registered as custom function in your ORM.%n	To fix this issue, you\
                   have three options:%n	1) If you do want to use advanced, dialect\
                   specific, SQL functions within JPQL, make sure to make these functions\
                   available to your ORM through custom functions and register these with\
                   your JPATemplates instance.%n	2) Use JPASQLQuery instead. This allows\
                   you to generate a pure SQL query based on your JPA metamodel.%n	3)\
                   Consider using the Blaze-Persistence QueryDSL integration.\
                   Blaze-Persistence is an extension on top of JPA that makes various SQL\
                   specific functions like window functions available to JPQL.\
                  """,
                  operator.name()),
              e);
        } else {
          throw e;
        }
      }
    }

    inCaseOperation = oldInCaseOperation;
    wrapElements = oldWrapElements;
  }

  private void visitNumCast(List<? extends Expression<?>> args) {
    @SuppressWarnings("unchecked") // this is the second argument's type
    var rightArg = (Constant<Class<?>>) args.get(1);

    final Class<?> targetType = rightArg.getConstant();
    final var typeName = templates.getTypeForCast(targetType);
    visitOperation(
        targetType, JPQLOps.CAST, Arrays.asList(args.get(0), ConstantImpl.create(typeName)));
  }

  private void visitPathInCollection(
      Class<?> type, Operator operator, List<? extends Expression<?>> args) {
    Path<?> lhs = (Path<?>) args.get(0);
    @SuppressWarnings("unchecked")
    Constant<? extends Collection<?>> rhs = (Constant<? extends Collection<?>>) args.get(1);
    if (entityManager != null
        && !templates.isPathInEntitiesSupported()
        && args.get(0).getType().isAnnotationPresent(Entity.class)) {
      final var metamodel = entityManager.getMetamodel();
      final var util = entityManager.getEntityManagerFactory().getPersistenceUnitUtil();
      final EntityType<?> entityType = metamodel.entity(args.get(0).getType());
      if (entityType.hasSingleIdAttribute()) {
        SingularAttribute<?, ?> id = getIdProperty(entityType);
        // turn lhs into id path
        lhs = ExpressionUtils.path(id.getJavaType(), lhs, id.getName());
        // turn rhs into id collection
        Set<Object> ids = new HashSet<>();
        for (Object entity : rhs.getConstant()) {
          ids.add(util.getIdentifier(entity));
        }
        rhs = ConstantImpl.create(ids);
        args = Arrays.asList(lhs, rhs);
      }
    }

    super.visitOperation(type, operator, args);
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  private SingularAttribute<?, ?> getIdProperty(EntityType entity) {
    final Set<SingularAttribute> singularAttributes = entity.getSingularAttributes();
    for (final SingularAttribute singularAttribute : singularAttributes) {
      if (singularAttribute.isId()) {
        return singularAttribute;
      }
    }
    return null;
  }

  private boolean isCollectionPathWithConverterToBasicType(Path<?> path, Metamodel metamodel) {

    PathMetadata metadata = path.getMetadata();
    if (metadata.getPathType() != PathType.PROPERTY
        || metadata.getParent() == null
        || !metadata.getParent().getMetadata().isRoot()) {
      return false;
    }
    Class<?> owningEntityJavaType = metadata.getParent().getType();
    String attributeName = metadata.getName();
    try {
      EntityType<?> entityType = metamodel.entity(owningEntityJavaType);
      Attribute<?, ?> attribute = entityType.getAttribute(attributeName);
      boolean isJavaCollection =
          java.util.Collection.class.isAssignableFrom(attribute.getJavaType());
      boolean isPersistentBasic =
          attribute.getPersistentAttributeType() == Attribute.PersistentAttributeType.BASIC;
      return isJavaCollection && isPersistentBasic;
    } catch (IllegalArgumentException e) {
      System.err.println(
          "QueryDSL-JPA (DEBUG): Metamodel lookup failed for " + path + ": " + e.getMessage());
      return false;
    }
  }

  private boolean isQuantifiedCollectionPath(Expression<?> expr) {
    if (expr instanceof Operation<?> operation
        && (operation.getOperator() == Ops.QuantOps.ANY
            || operation.getOperator() == Ops.QuantOps.ALL)
        && !templates.wrapElements(operation.getOperator())
        && operation.getArg(0) instanceof Path<?> path) {
      return Collection.class.isAssignableFrom(path.getType())
          && path.getMetadata().getPathType() == PathType.PROPERTY;
    }
    return false;
  }

  @SuppressWarnings("unchecked")
  private Expression<?> quantifiedSubQuery(Operation<?> quantified) {
    var collection = (Path<?>) quantified.getArg(0);
    Class<?> elementType =
        collection instanceof ParameterizedExpression<?> parameterized
            ? parameterized.getParameter(0)
            : Object.class;
    var element = ExpressionUtils.path(elementType, ExpressionUtils.createRootVariable(collection));
    var metadata = new DefaultQueryMetadata();
    metadata.addJoin(JoinType.DEFAULT, ExpressionUtils.as((Path) collection, (Path) element));
    metadata.setProjection(element);
    return ExpressionUtils.operation(
        quantified.getType(),
        quantified.getOperator(),
        new SubQueryExpressionImpl<>(elementType, metadata));
  }

  private void visitAnyInPath(
      Class<?> type, Operator operator, List<? extends Expression<?>> args) {
    Expression<?> collectionExpression = args.get(1);

    if (this.entityManager != null && collectionExpression instanceof Path<?>) {
      Path<?> collectionPath = (Path<?>) collectionExpression;
      jakarta.persistence.metamodel.Metamodel metamodel = this.entityManager.getMetamodel();
      if (isCollectionPathWithConverterToBasicType(collectionPath, metamodel)) {
        String effectiveOperatorForMessage =
            (operator == Ops.IN)
                ? "MEMBER OF (translated from IN)"
                : "NOT MEMBER OF (translated from NOT IN)";
        throw new com.querydsl.core.QueryException(
            "QueryDSL Error: Path '"
                + collectionPath
                + "' is a Java collection mapped via a JPA @Converter to a basic database type. "
                + "The QueryDSL operation '"
                + operator.toString()
                + "' on this path, which would typically translate to JPQL '"
                + effectiveOperatorForMessage
                + "', "
                + "is not supported by JPA/Hibernate for such converted attributes as they are not treated as queryable 'plural paths'. "
                + "Consider alternative query strategies (e.g., native queries with database-specific functions) "
                + "or re-evaluate your entity mapping strategy.");
      }
    }
    super.visitOperation(
        type, operator == Ops.IN ? JPQLOps.MEMBER_OF : JPQLOps.NOT_MEMBER_OF, args);
  }

  @SuppressWarnings("unchecked")
  private List<? extends Expression<?>> normalizeNumericArgs(List<? extends Expression<?>> args) {
    // we do not yet let it produce these types
    // we verify the types with isAssignableFrom()
    @SuppressWarnings("unchecked")
    List<? extends Expression<? extends Number>> potentialArgs =
        (List<? extends Expression<? extends Number>>) args;
    var hasConstants = false;
    Class<? extends Number> numType = null;
    for (Expression<? extends Number> arg : potentialArgs) {
      if (Number.class.isAssignableFrom(arg.getType())) {
        if (arg instanceof Constant<?>) {
          hasConstants = true;
        } else {
          numType = arg.getType();
        }
      }
    }
    if (hasConstants && numType != null) {
      // now we do let the potentialArgs help us
      final List<Expression<?>> newArgs = new ArrayList<>(args.size());
      for (final Expression<? extends Number> arg : potentialArgs) {
        if (arg instanceof Constant<?>
            && Number.class.isAssignableFrom(arg.getType())
            && !arg.getType().equals(numType)) {
          final Number number = ((Constant<? extends Number>) arg).getConstant();
          newArgs.add(ConstantImpl.create(MathUtils.cast(number, numType)));
        } else {
          newArgs.add(arg);
        }
      }
      return newArgs;
    } else {
      // the types are all non-constants, or not Number expressions
      return potentialArgs;
    }
  }
}
