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
package com.querydsl.lucene;

import com.querydsl.core.QueryMetadata;
import com.querydsl.core.types.Constant;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Operation;
import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.OrderSpecifier.NullHandling;
import com.querydsl.core.types.ParamExpression;
import com.querydsl.core.types.ParamNotSetException;
import com.querydsl.core.types.ParameterizedExpression;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.PathType;
import com.querydsl.vector.VectorOps;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.KnnFloatVectorQuery;
import org.apache.lucene.search.MatchAllDocsQuery;
import org.apache.lucene.search.MatchNoDocsQuery;
import org.apache.lucene.search.PhraseQuery;
import org.apache.lucene.search.PrefixQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.Sort;
import org.apache.lucene.search.SortField;
import org.apache.lucene.search.SortedNumericSortField;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.search.TermRangeQuery;
import org.apache.lucene.search.WildcardQuery;
import org.jetbrains.annotations.Nullable;

/**
 * Serializes Querydsl predicates to Lucene queries.
 *
 * <p>Numeric paths are matched as {@code IntPoint}, {@code LongPoint}, {@code FloatPoint} or {@code
 * DoublePoint} values. Keyword paths, and paths of any type other than {@code String} or a number,
 * are matched as one untokenized term holding the value's {@code toString()}. Other {@code String}
 * paths are matched as tokenized text. Operators Lucene cannot express are rejected with an {@link
 * UnsupportedOperationException}.
 */
public class LuceneSerializer {

  public static final LuceneSerializer DEFAULT = new LuceneSerializer(false, true);

  private static final String LOWER_CASE_HINT =
      " is not supported by Lucene, index the field with a lower casing analyzer"
          + " and use a LuceneSerializer with lowerCase enabled instead";

  private static final UnaryOperator<String> LIKE_WILDCARDS =
      pattern -> pattern.replace('%', '*').replace('_', '?');

  private final boolean lowerCase;

  private final boolean splitTerms;

  private final Set<Path<?>> keywordPaths;

  /**
   * @param lowerCase lower case text operands, matching fields indexed with a lower casing analyzer
   * @param splitTerms split text operands on whitespace, matching tokenized fields
   * @param keywordPaths {@code String} paths indexed as one untokenized term
   */
  public LuceneSerializer(boolean lowerCase, boolean splitTerms, Path<?>... keywordPaths) {
    this.lowerCase = lowerCase;
    this.splitTerms = splitTerms;
    this.keywordPaths = Set.of(keywordPaths);
  }

  /** Whether values of the path are indexed as one untokenized term */
  public boolean isKeyword(Path<?> path) {
    var type = valueType(path);
    if (Number.class.isAssignableFrom(type)) {
      return false;
    }
    var metadata = path.getMetadata();
    var fieldPath = metadata.getPathType() == PathType.COLLECTION_ANY ? metadata.getParent() : path;
    return type != String.class || keywordPaths.contains(fieldPath);
  }

  static Class<?> valueType(Path<?> path) {
    if (path instanceof ParameterizedExpression<?> parameterized
        && Collection.class.isAssignableFrom(path.getType())) {
      return parameterized.getParameter(0);
    }
    return path.getType();
  }

  public Query toQuery(Expression<?> expr, QueryMetadata metadata) {
    var extracted = ExpressionUtils.extract(expr);
    if (extracted instanceof Operation<?> operation) {
      return toQuery(operation, metadata);
    }
    throw new UnsupportedOperationException("Unsupported predicate " + extracted);
  }

  private Query toQuery(Operation<?> operation, QueryMetadata metadata) {
    var operator = operation.getOperator();
    if (operator == LuceneOps.NATIVE_QUERY) {
      return (Query) ((Constant<?>) operation.getArg(0)).getConstant();
    }
    if (operator == LuceneOps.KNN) {
      return toKnnQuery(operation, null, metadata);
    }
    if (!(operator instanceof Ops ops)) {
      throw unsupportedOperatorException(operator);
    }
    return switch (ops) {
      case AND -> toConjunctionQuery(operation, metadata);
      case OR -> toBooleanQuery(operation, Occur.SHOULD, metadata);
      case NOT -> negate(toQuery(operation.getArg(0), metadata));
      case EQ -> toEqualsQuery(operation, metadata);
      case NE -> negate(toEqualsQuery(operation, metadata));
      case IN -> toInQuery(operation, metadata);
      case NOT_IN -> negate(toInQuery(operation, metadata));
      case LIKE -> toWildcardQuery(operation, metadata, false, false, LIKE_WILDCARDS);
      case STARTS_WITH ->
          toWildcardQuery(operation, metadata, false, true, LuceneSerializer::escapeWildcards);
      case ENDS_WITH ->
          toWildcardQuery(operation, metadata, true, false, LuceneSerializer::escapeWildcards);
      case STRING_CONTAINS ->
          toWildcardQuery(operation, metadata, true, true, LuceneSerializer::escapeWildcards);
      case BETWEEN ->
          toRangeQuery(operation, operation.getArg(1), operation.getArg(2), true, metadata);
      case LT -> toRangeQuery(operation, null, operation.getArg(1), false, metadata);
      case GT -> toRangeQuery(operation, operation.getArg(1), null, false, metadata);
      case LOE -> toRangeQuery(operation, null, operation.getArg(1), true, metadata);
      case GOE -> toRangeQuery(operation, operation.getArg(1), null, true, metadata);
      case EQ_IGNORE_CASE, LIKE_IC, STARTS_WITH_IC, ENDS_WITH_IC, STRING_CONTAINS_IC ->
          throw new UnsupportedOperationException(ops + LOWER_CASE_HINT);
      default -> throw unsupportedOperatorException(ops);
    };
  }

  private static UnsupportedOperationException unsupportedOperatorException(Operator operator) {
    return new UnsupportedOperationException(operator + " is not supported by Lucene queries");
  }

  private Query toBooleanQuery(Operation<?> operation, Occur occur, QueryMetadata metadata) {
    return toBooleanQuery(flatten(operation, new ArrayList<>()), occur, metadata);
  }

  private Query toBooleanQuery(List<Expression<?>> clauses, Occur occur, QueryMetadata metadata) {
    var builder = new BooleanQuery.Builder();
    clauses.forEach(clause -> builder.add(toQuery(clause, metadata), occur));
    return builder.build();
  }

  private static List<Expression<?>> flatten(Operation<?> operation, List<Expression<?>> clauses) {
    for (Expression<?> arg : operation.getArgs()) {
      if (ExpressionUtils.extract(arg) instanceof Operation<?> child
          && child.getOperator() == operation.getOperator()) {
        flatten(child, clauses);
      } else {
        clauses.add(arg);
      }
    }
    return clauses;
  }

  private Query toConjunctionQuery(Operation<?> operation, QueryMetadata metadata) {
    var clauses = flatten(operation, new ArrayList<>());
    var knnClauses =
        clauses.stream()
            .map(ExpressionUtils::extract)
            .filter(
                clause ->
                    clause instanceof Operation<?> clauseOperation
                        && clauseOperation.getOperator() == LuceneOps.KNN)
            .toList();
    if (knnClauses.size() != 1) {
      return toBooleanQuery(clauses, Occur.MUST, metadata);
    }
    var knnClause = (Operation<?>) knnClauses.get(0);
    clauses.removeIf(clause -> ExpressionUtils.extract(clause) == knnClause);
    return toKnnQuery(knnClause, toBooleanQuery(clauses, Occur.FILTER, metadata), metadata);
  }

  private Query toKnnQuery(Operation<?> operation, @Nullable Query filter, QueryMetadata metadata) {
    var field = toField((Path<?>) operation.getArg(0));
    var target = (float[]) resolveOperandValue(operation.getArg(1), metadata);
    var k = (Integer) resolveOperandValue(operation.getArg(2), metadata);
    return new KnnFloatVectorQuery(field, target, k, filter);
  }

  private static Query negate(Query query) {
    return new BooleanQuery.Builder()
        .add(query, Occur.MUST_NOT)
        .add(MatchAllDocsQuery.INSTANCE, Occur.MUST)
        .build();
  }

  private Query toEqualsQuery(Operation<?> operation, QueryMetadata metadata) {
    var path = extractFieldPath(operation.getArg(0));
    var field = toField(path);
    var rightOperand = operation.getArg(1);
    var pointType = pointType(path);
    if (pointType != null && !isLuceneElement(rightOperand)) {
      var number = toNumber(resolveOperandValue(rightOperand, metadata), path);
      return pointType.toExactNumberQuery(field, pointType.narrow(number));
    }
    return toPhraseOrTermQuery(field, resolveTerms(path, rightOperand, metadata));
  }

  private Query toInQuery(Operation<?> operation, QueryMetadata metadata) {
    var path = extractFieldPath(operation.getArg(0));
    var field = toField(path);
    var operands = (Collection<?>) resolveOperandValue(operation.getArg(1), metadata);
    if (operands.isEmpty()) {
      return MatchNoDocsQuery.INSTANCE;
    }
    var pointType = pointType(path);
    if (pointType != null) {
      return pointType.toNumberSetQuery(
          field,
          operands.stream().map(operand -> pointType.narrow(toNumber(operand, path))).toList());
    }
    var builder = new BooleanQuery.Builder();
    for (Object operand : operands) {
      builder.add(toPhraseOrTermQuery(field, operandTerms(path, operand)), Occur.SHOULD);
    }
    return builder.build();
  }

  private static Query toPhraseOrTermQuery(String field, String[] terms) {
    if (terms.length > 1) {
      return new PhraseQuery(field, terms);
    }
    return new TermQuery(new Term(field, terms[0]));
  }

  private Query toWildcardQuery(
      Operation<?> operation,
      QueryMetadata metadata,
      boolean leading,
      boolean trailing,
      UnaryOperator<String> literal) {
    var path = extractFieldPath(operation.getArg(0));
    var field = toField(path);
    var terms = resolveTerms(path, operation.getArg(1), metadata);
    if (terms.length == 1 && !leading && trailing) {
      return new PrefixQuery(new Term(field, terms[0]));
    }
    var builder = new BooleanQuery.Builder();
    for (var i = 0; i < terms.length; i++) {
      var start = i > 0 || leading ? "*" : "";
      var end = i < terms.length - 1 || trailing ? "*" : "";
      var query = new WildcardQuery(new Term(field, start + literal.apply(terms[i]) + end));
      if (terms.length == 1) {
        return query;
      }
      builder.add(query, Occur.MUST);
    }
    return builder.build();
  }

  private static String escapeWildcards(String term) {
    return term.replace("\\", "\\\\").replace("*", "\\*").replace("?", "\\?");
  }

  private Query toRangeQuery(
      Operation<?> operation,
      @Nullable Expression<?> min,
      @Nullable Expression<?> max,
      boolean inclusive,
      QueryMetadata metadata) {
    var path = extractFieldPath(operation.getArg(0));
    var field = toField(path);
    var minValue = min != null ? resolveOperandValue(min, metadata) : null;
    var maxValue = max != null ? resolveOperandValue(max, metadata) : null;
    var pointType = pointType(path);
    if (pointType != null) {
      return pointType.toNumericRangeQuery(
          field,
          minValue != null ? pointType.narrow(toNumber(minValue, path)) : null,
          maxValue != null ? pointType.narrow(toNumber(maxValue, path)) : null,
          inclusive);
    }
    if (valueType(path) != String.class) {
      throw new UnsupportedOperationException(
          "Range queries need a String or numeric path, but "
              + path
              + " is a "
              + valueType(path).getName()
              + " whose toString() does not sort in value order");
    }
    return TermRangeQuery.newStringRange(
        field,
        minValue != null ? normalize(path, minValue) : null,
        maxValue != null ? normalize(path, maxValue) : null,
        inclusive,
        inclusive);
  }

  @Nullable
  private static PointType pointType(Path<?> path) {
    var type = valueType(path);
    return Number.class.isAssignableFrom(type) ? PointType.of(type) : null;
  }

  private static Number toNumber(Object operand, Path<?> path) {
    if (operand instanceof Number number) {
      return number;
    }
    throw new IllegalArgumentException(
        operand + " is not a number, but " + path + " is a " + valueType(path).getName());
  }

  private Path<?> extractFieldPath(Expression<?> expr) {
    rejectVectorOperand(expr);
    if (expr instanceof Path<?> path) {
      return path;
    } else if (expr instanceof Operation<?> operation
        && (operation.getOperator() == Ops.LOWER || operation.getOperator() == Ops.UPPER)
        && operation.getArg(0) instanceof Path<?> path) {
      if (lowerCase) {
        return path;
      }
      throw new UnsupportedOperationException(operation.getOperator() + LOWER_CASE_HINT);
    }
    throw new UnsupportedOperationException(
        "Lucene queries can only test document fields, not " + expr);
  }

  static void rejectVectorDistance(Expression<?> expr) {
    if (expr instanceof Operation<?> operation && operation.getOperator() instanceof VectorOps) {
      throw new UnsupportedOperationException(
          operation.getOperator()
              + " cannot be computed by Lucene, which only ranks the hits of"
              + " LuceneExpressions.knn by the similarity function of the vector field");
    }
  }

  private static void rejectVectorOperand(Expression<?> expr) {
    rejectVectorDistance(expr);
    if (expr.getType() == float[].class) {
      throw new UnsupportedOperationException(
          "Vector field " + expr + " can only be searched with LuceneExpressions.knn");
    }
  }

  public String toField(Path<?> path) {
    PathMetadata pathMetadata = path.getMetadata();
    if (pathMetadata.getPathType() == PathType.COLLECTION_ANY) {
      return toField(pathMetadata.getParent());
    }
    var parent = pathMetadata.getParent();
    if (parent != null && parent.getMetadata().getPathType() != PathType.VARIABLE) {
      return toField(parent) + "." + pathMetadata.getName();
    }
    return pathMetadata.getName();
  }

  private static boolean isLuceneElement(Expression<?> expr) {
    return expr instanceof Operation<?> operation
        && (operation.getOperator() == LuceneOps.PHRASE_TEXT
            || operation.getOperator() == LuceneOps.TERM_TEXT);
  }

  static Object resolveOperandValue(Expression<?> expr, QueryMetadata metadata) {
    if (expr instanceof Constant<?> constant) {
      return constant.getConstant();
    } else if (expr instanceof ParamExpression<?> param) {
      var parameterValue = metadata.getParams().get(param);
      if (parameterValue == null) {
        throw new ParamNotSetException(param);
      }
      return parameterValue;
    }
    throw new UnsupportedOperationException(
        "Lucene queries only accept constants and parameters as operands, not " + expr);
  }

  private String[] resolveTerms(Path<?> path, Expression<?> expr, QueryMetadata metadata) {
    if (isLuceneElement(expr)) {
      var operation = (Operation<?>) expr;
      var text = ((Constant<?>) operation.getArg(0)).getConstant().toString();
      return operation.getOperator() == LuceneOps.PHRASE_TEXT ? split(text) : new String[] {text};
    }
    return operandTerms(path, resolveOperandValue(expr, metadata));
  }

  private String[] operandTerms(Path<?> path, Object operand) {
    return isKeyword(path) ? new String[] {operand.toString()} : toTerms(operand);
  }

  private String normalize(Path<?> path, Object operand) {
    var text = operand.toString();
    return lowerCase && !isKeyword(path) ? text.toLowerCase(Locale.ROOT) : text;
  }

  /** Converts a text operand to the terms to match, override to customize */
  protected String[] toTerms(Object operand) {
    var text = operand.toString();
    if (lowerCase) {
      text = text.toLowerCase(Locale.ROOT);
    }
    return splitTerms ? split(text) : new String[] {text};
  }

  private static String[] split(String text) {
    var stripped = text.strip();
    return stripped.isEmpty() ? new String[] {stripped} : stripped.split("\\s+");
  }

  public Sort toSort(List<? extends OrderSpecifier<?>> orderBys) {
    return new Sort(orderBys.stream().map(this::toSortField).toArray(SortField[]::new));
  }

  /**
   * Numeric paths sort on {@code SortedNumericDocValues} (as written by {@code IntField}, {@code
   * LongField}, ...), other paths on {@code SortedDocValues}. Override for other doc values.
   */
  protected SortField toSortField(OrderSpecifier<?> orderSpecifier) {
    if (orderSpecifier.getNullHandling() != NullHandling.Default) {
      throw new UnsupportedOperationException(
          "nullsFirst/nullsLast is not supported, pass a Sort with SortField.setMissingValue");
    }
    var field = toField(extractFieldPath(orderSpecifier.getTarget()));
    var reverse = !orderSpecifier.isAscending();
    var pointType = PointType.lookup(orderSpecifier.getTarget().getType());
    if (pointType != null) {
      return new SortedNumericSortField(field, pointType.sortType(), reverse);
    }
    return new SortField(field, SortField.Type.STRING, reverse);
  }
}
