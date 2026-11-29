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
import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.core.types.PathType;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.apache.lucene.document.DoublePoint;
import org.apache.lucene.document.FloatPoint;
import org.apache.lucene.document.IntPoint;
import org.apache.lucene.document.LongPoint;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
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
 * <p>String operands are matched as terms, numeric operands as {@code IntPoint}, {@code LongPoint},
 * {@code FloatPoint} or {@code DoublePoint} values. Operators Lucene cannot express are rejected
 * with an {@link UnsupportedOperationException}.
 */
public class LuceneSerializer {

  public static final LuceneSerializer DEFAULT = new LuceneSerializer(false, true);

  private final boolean lowerCase;

  private final boolean splitTerms;

  /**
   * @param lowerCase lower case string operands, matching fields indexed with a lower casing
   *     analyzer
   * @param splitTerms split string operands on whitespace, matching tokenized fields
   */
  public LuceneSerializer(boolean lowerCase, boolean splitTerms) {
    this.lowerCase = lowerCase;
    this.splitTerms = splitTerms;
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
    if (operator == LuceneOps.LUCENE_QUERY) {
      return (Query) ((Constant<?>) operation.getArg(0)).getConstant();
    }
    if (!(operator instanceof Ops ops)) {
      throw unsupported(operator);
    }
    return switch (ops) {
      case AND -> bool(operation, Occur.MUST, metadata);
      case OR -> bool(operation, Occur.SHOULD, metadata);
      case NOT -> not(toQuery(operation.getArg(0), metadata));
      case EQ -> eq(operation, metadata);
      case NE -> not(eq(operation, metadata));
      case IN -> in(operation, metadata);
      case NOT_IN -> not(in(operation, metadata));
      case LIKE -> like(operation, metadata);
      case STARTS_WITH -> startsWith(operation, metadata);
      case ENDS_WITH -> endsWith(operation, metadata);
      case STRING_CONTAINS -> contains(operation, metadata);
      case BETWEEN -> range(operation, operation.getArg(1), operation.getArg(2), true, metadata);
      case LT -> range(operation, null, operation.getArg(1), false, metadata);
      case GT -> range(operation, operation.getArg(1), null, false, metadata);
      case LOE -> range(operation, null, operation.getArg(1), true, metadata);
      case GOE -> range(operation, operation.getArg(1), null, true, metadata);
      case EQ_IGNORE_CASE, LIKE_IC, STARTS_WITH_IC, ENDS_WITH_IC, STRING_CONTAINS_IC ->
          throw new UnsupportedOperationException(
              ops
                  + " is not supported by Lucene, index the field with a lower casing analyzer"
                  + " and use a LuceneSerializer with lowerCase enabled instead");
      default -> throw unsupported(ops);
    };
  }

  private static UnsupportedOperationException unsupported(Operator operator) {
    return new UnsupportedOperationException(operator + " is not supported by Lucene queries");
  }

  private Query bool(Operation<?> operation, Occur occur, QueryMetadata metadata) {
    var builder = new BooleanQuery.Builder();
    for (Expression<?> arg : operation.getArgs()) {
      var query = toQuery(arg, metadata);
      if (query instanceof BooleanQuery bq
          && bq.getMinimumNumberShouldMatch() == 0
          && bq.clauses().stream().allMatch(clause -> clause.occur() == occur)) {
        bq.clauses().forEach(builder::add);
      } else {
        builder.add(query, occur);
      }
    }
    return builder.build();
  }

  private static Query not(Query query) {
    return new BooleanQuery.Builder()
        .add(query, Occur.MUST_NOT)
        .add(MatchAllDocsQuery.INSTANCE, Occur.MUST)
        .build();
  }

  protected Query eq(Operation<?> operation, QueryMetadata metadata) {
    var path = getPath(operation.getArg(0));
    var field = toField(path);
    var rhs = operation.getArg(1);
    if (!isLuceneElement(rhs) && value(rhs, metadata) instanceof Number number) {
      return exact(numberType(path, number), field, number);
    }
    return phraseOrTerm(field, terms(rhs, metadata));
  }

  protected Query in(Operation<?> operation, QueryMetadata metadata) {
    var path = getPath(operation.getArg(0));
    var field = toField(path);
    var values = (Collection<?>) value(operation.getArg(1), metadata);
    if (!values.isEmpty() && values.iterator().next() instanceof Number number) {
      return set(numberType(path, number), field, values);
    }
    var builder = new BooleanQuery.Builder();
    for (Object value : values) {
      builder.add(phraseOrTerm(field, convert(value)), Occur.SHOULD);
    }
    return builder.build();
  }

  private static Query phraseOrTerm(String field, String[] terms) {
    if (terms.length > 1) {
      return new PhraseQuery(field, terms);
    }
    return new TermQuery(new Term(field, terms[0]));
  }

  protected Query like(Operation<?> operation, QueryMetadata metadata) {
    var field = toField(getPath(operation.getArg(0)));
    var terms = terms(operation.getArg(1), metadata);
    for (var i = 0; i < terms.length; i++) {
      terms[i] = terms[i].replace('%', '*').replace('_', '?');
    }
    if (terms.length > 1) {
      return wildcards(field, terms, "*", "*", "*", "*");
    }
    return new WildcardQuery(new Term(field, terms[0]));
  }

  protected Query startsWith(Operation<?> operation, QueryMetadata metadata) {
    var field = toField(getPath(operation.getArg(0)));
    var terms = terms(operation.getArg(1), metadata);
    if (terms.length > 1) {
      return wildcards(field, escape(terms), "", "*", "*", "*");
    }
    return new PrefixQuery(new Term(field, terms[0]));
  }

  protected Query endsWith(Operation<?> operation, QueryMetadata metadata) {
    var field = toField(getPath(operation.getArg(0)));
    var terms = escape(terms(operation.getArg(1), metadata));
    if (terms.length > 1) {
      return wildcards(field, terms, "*", "*", "*", "");
    }
    return new WildcardQuery(new Term(field, "*" + terms[0]));
  }

  protected Query contains(Operation<?> operation, QueryMetadata metadata) {
    var field = toField(getPath(operation.getArg(0)));
    var terms = escape(terms(operation.getArg(1), metadata));
    if (terms.length > 1) {
      return wildcards(field, terms, "*", "*", "*", "*");
    }
    return new WildcardQuery(new Term(field, "*" + terms[0] + "*"));
  }

  private static Query wildcards(
      String field,
      String[] terms,
      String firstPrefix,
      String suffix,
      String prefix,
      String lastSuffix) {
    var builder = new BooleanQuery.Builder();
    for (var i = 0; i < terms.length; i++) {
      var start = i == 0 ? firstPrefix : prefix;
      var end = i == terms.length - 1 ? lastSuffix : suffix;
      builder.add(new WildcardQuery(new Term(field, start + terms[i] + end)), Occur.MUST);
    }
    return builder.build();
  }

  private static String[] escape(String[] terms) {
    var escaped = new String[terms.length];
    for (var i = 0; i < terms.length; i++) {
      escaped[i] = terms[i].replace("\\", "\\\\").replace("*", "\\*").replace("?", "\\?");
    }
    return escaped;
  }

  protected Query range(
      Operation<?> operation,
      @Nullable Expression<?> min,
      @Nullable Expression<?> max,
      boolean inclusive,
      QueryMetadata metadata) {
    var path = getPath(operation.getArg(0));
    var field = toField(path);
    var minValue = min != null ? value(min, metadata) : null;
    var maxValue = max != null ? value(max, metadata) : null;
    if (minValue instanceof Number || maxValue instanceof Number) {
      var type = numberType(path, minValue != null ? minValue : maxValue);
      return numericRange(type, field, (Number) minValue, (Number) maxValue, inclusive);
    }
    return TermRangeQuery.newStringRange(
        field,
        min != null ? terms(min, metadata)[0] : null,
        max != null ? terms(max, metadata)[0] : null,
        inclusive,
        inclusive);
  }

  protected Query numericRange(
      Class<?> type, String field, @Nullable Number min, @Nullable Number max, boolean inclusive) {
    if (isInt(type)) {
      var lower = min != null ? min.intValue() : Integer.MIN_VALUE;
      var upper = max != null ? max.intValue() : Integer.MAX_VALUE;
      if (!inclusive
          && (min != null && lower++ == Integer.MAX_VALUE
              || max != null && upper-- == Integer.MIN_VALUE)) {
        return MatchNoDocsQuery.INSTANCE;
      }
      return IntPoint.newRangeQuery(field, lower, upper);
    } else if (type == Long.class) {
      var lower = min != null ? min.longValue() : Long.MIN_VALUE;
      var upper = max != null ? max.longValue() : Long.MAX_VALUE;
      if (!inclusive
          && (min != null && lower++ == Long.MAX_VALUE
              || max != null && upper-- == Long.MIN_VALUE)) {
        return MatchNoDocsQuery.INSTANCE;
      }
      return LongPoint.newRangeQuery(field, lower, upper);
    } else if (type == Float.class) {
      var lower = min != null ? min.floatValue() : Float.NEGATIVE_INFINITY;
      var upper = max != null ? max.floatValue() : Float.POSITIVE_INFINITY;
      if (!inclusive) {
        lower = min != null ? FloatPoint.nextUp(lower) : lower;
        upper = max != null ? FloatPoint.nextDown(upper) : upper;
      }
      return FloatPoint.newRangeQuery(field, lower, upper);
    } else if (type == Double.class) {
      var lower = min != null ? min.doubleValue() : Double.NEGATIVE_INFINITY;
      var upper = max != null ? max.doubleValue() : Double.POSITIVE_INFINITY;
      if (!inclusive) {
        lower = min != null ? DoublePoint.nextUp(lower) : lower;
        upper = max != null ? DoublePoint.nextDown(upper) : upper;
      }
      return DoublePoint.newRangeQuery(field, lower, upper);
    }
    throw unsupportedNumber(type);
  }

  private static Query exact(Class<?> type, String field, Number value) {
    if (isInt(type)) {
      return IntPoint.newExactQuery(field, value.intValue());
    } else if (type == Long.class) {
      return LongPoint.newExactQuery(field, value.longValue());
    } else if (type == Float.class) {
      return FloatPoint.newExactQuery(field, value.floatValue());
    } else if (type == Double.class) {
      return DoublePoint.newExactQuery(field, value.doubleValue());
    }
    throw unsupportedNumber(type);
  }

  private static Query set(Class<?> type, String field, Collection<?> values) {
    var numbers = values.stream().map(Number.class::cast).toList();
    if (isInt(type)) {
      return IntPoint.newSetQuery(field, numbers.stream().mapToInt(Number::intValue).toArray());
    } else if (type == Long.class) {
      return LongPoint.newSetQuery(field, numbers.stream().mapToLong(Number::longValue).toArray());
    } else if (type == Float.class) {
      var floats = new float[numbers.size()];
      for (var i = 0; i < floats.length; i++) {
        floats[i] = numbers.get(i).floatValue();
      }
      return FloatPoint.newSetQuery(field, floats);
    } else if (type == Double.class) {
      return DoublePoint.newSetQuery(
          field, numbers.stream().mapToDouble(Number::doubleValue).toArray());
    }
    throw unsupportedNumber(type);
  }

  static boolean isInt(Class<?> type) {
    return type == Integer.class || type == Short.class || type == Byte.class;
  }

  private static Class<?> numberType(Path<?> path, Object value) {
    return Number.class.isAssignableFrom(path.getType()) ? path.getType() : value.getClass();
  }

  static UnsupportedOperationException unsupportedNumber(Class<?> type) {
    return new UnsupportedOperationException(
        "Numeric type "
            + type.getName()
            + " has no Lucene point field, use Integer, Long, Float or Double");
  }

  Path<?> getPath(Expression<?> expr) {
    if (expr instanceof Path<?> path) {
      return path;
    } else if (expr instanceof Operation<?> operation
        && (operation.getOperator() == Ops.LOWER || operation.getOperator() == Ops.UPPER)
        && operation.getArg(0) instanceof Path<?> path) {
      return path;
    }
    throw new UnsupportedOperationException(
        "Lucene queries can only test document fields, not " + expr);
  }

  public String toField(Path<?> path) {
    PathMetadata md = path.getMetadata();
    if (md.getPathType() == PathType.COLLECTION_ANY) {
      return toField(md.getParent());
    }
    var parent = md.getParent();
    if (parent != null && parent.getMetadata().getPathType() != PathType.VARIABLE) {
      return toField(parent) + "." + md.getName();
    }
    return md.getName();
  }

  private static boolean isLuceneElement(Expression<?> expr) {
    return expr instanceof Operation<?> operation
        && (operation.getOperator() == LuceneOps.PHRASE
            || operation.getOperator() == LuceneOps.TERM);
  }

  static Object value(Expression<?> expr, QueryMetadata metadata) {
    if (expr instanceof Constant<?> constant) {
      return constant.getConstant();
    } else if (expr instanceof ParamExpression<?> param) {
      var value = metadata.getParams().get(param);
      if (value == null) {
        throw new ParamNotSetException(param);
      }
      return value;
    }
    throw new UnsupportedOperationException(
        "Lucene queries only accept constants and parameters as operands, not " + expr);
  }

  private String[] terms(Expression<?> expr, QueryMetadata metadata) {
    if (isLuceneElement(expr)) {
      var operation = (Operation<?>) expr;
      var text = ((Constant<?>) operation.getArg(0)).getConstant().toString();
      return operation.getOperator() == LuceneOps.PHRASE ? text.split("\\s+") : new String[] {text};
    }
    return convert(value(expr, metadata));
  }

  /** Converts a string operand to the terms to match, override to customize */
  protected String[] convert(Object value) {
    var str = value.toString();
    if (lowerCase) {
      str = str.toLowerCase(Locale.ROOT);
    }
    if (splitTerms && !str.isEmpty()) {
      return str.split("\\s+");
    }
    return new String[] {str};
  }

  public Sort toSort(List<? extends OrderSpecifier<?>> orderBys) {
    return new Sort(orderBys.stream().map(this::toSortField).toArray(SortField[]::new));
  }

  /**
   * Numeric paths sort on {@code SortedNumericDocValues} (as written by {@code IntField}, {@code
   * LongField}, ...), other paths on {@code SortedDocValues}. Override for other doc values.
   */
  protected SortField toSortField(OrderSpecifier<?> order) {
    if (order.getNullHandling() != NullHandling.Default) {
      throw new UnsupportedOperationException(
          "nullsFirst/nullsLast is not supported, pass a Sort with SortField.setMissingValue");
    }
    var field = toField(getPath(order.getTarget()));
    var reverse = !order.isAscending();
    var type = order.getTarget().getType();
    if (isInt(type)) {
      return new SortedNumericSortField(field, SortField.Type.INT, reverse);
    } else if (type == Long.class) {
      return new SortedNumericSortField(field, SortField.Type.LONG, reverse);
    } else if (type == Float.class) {
      return new SortedNumericSortField(field, SortField.Type.FLOAT, reverse);
    } else if (type == Double.class) {
      return new SortedNumericSortField(field, SortField.Type.DOUBLE, reverse);
    }
    return new SortField(field, SortField.Type.STRING, reverse);
  }
}
