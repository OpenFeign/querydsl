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

import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Templates;
import java.util.HashSet;
import java.util.Set;

/**
 * Templates for the operators CQL supports. {@link CqlSerializer} rejects every other operator,
 * such as {@code OR}, {@code NOT}, {@code !=} or {@code LIKE}.
 *
 * <p>The allow-list only covers operators. Template expressions such as {@code
 * Expressions.stringTemplate(...)} are written as given, and a {@code {0s}} argument in a template
 * is inlined into the CQL text instead of being bound. Never build templates from user input.
 */
public class CqlTemplates extends Templates {

  public static final CqlTemplates DEFAULT = new CqlTemplates();

  private final Set<Operator> supportedOperators = new HashSet<>();

  protected CqlTemplates() {
    addSupportedOperator(Ops.AND, "{0} and {1}");
    addSupportedOperator(Ops.EQ, "{0} = {1}");
    addSupportedOperator(Ops.IN, "{0} in {1}");
    addSupportedOperator(Ops.LT, "{0} < {1}");
    addSupportedOperator(Ops.LOE, "{0} <= {1}");
    addSupportedOperator(Ops.GT, "{0} > {1}");
    addSupportedOperator(Ops.GOE, "{0} >= {1}");
    addSupportedOperator(Ops.BETWEEN, "{0} >= {1} and {0} <= {2}");
    addSupportedOperator(Ops.CONTAINS_KEY, "{0} contains key {1}");
    addSupportedOperator(Ops.CONTAINS_VALUE, "{0} contains {1}");
    addSupportedOperator(Ops.AggOps.COUNT_ALL_AGG, "count(*)");
    addSupportedOperator(Ops.AggOps.COUNT_AGG, "count({0})");
    addSupportedOperator(Ops.AggOps.MIN_AGG, "min({0})");
    addSupportedOperator(Ops.AggOps.MAX_AGG, "max({0})");
    addSupportedOperator(Ops.AggOps.SUM_AGG, "sum({0})");
    addSupportedOperator(Ops.AggOps.AVG_AGG, "avg({0})");
    addSupportedOperator(CqlVectorOps.SIMILARITY_COSINE, "similarity_cosine({0}, {1})");
    addSupportedOperator(CqlVectorOps.SIMILARITY_EUCLIDEAN, "similarity_euclidean({0}, {1})");
    addSupportedOperator(CqlVectorOps.SIMILARITY_DOT_PRODUCT, "similarity_dot_product({0}, {1})");
  }

  protected final void addSupportedOperator(Operator operator, String pattern) {
    add(operator, pattern);
    supportedOperators.add(operator);
  }

  public boolean isSupported(Operator operator) {
    return supportedOperators.contains(operator);
  }
}
