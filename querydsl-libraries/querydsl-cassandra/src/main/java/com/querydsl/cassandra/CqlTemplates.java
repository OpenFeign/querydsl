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
 */
public class CqlTemplates extends Templates {

  public static final CqlTemplates DEFAULT = new CqlTemplates();

  private final Set<Operator> supported = new HashSet<>();

  protected CqlTemplates() {
    support(Ops.AND, "{0} and {1}");
    support(Ops.EQ, "{0} = {1}");
    support(Ops.IN, "{0} in {1}");
    support(Ops.LT, "{0} < {1}");
    support(Ops.LOE, "{0} <= {1}");
    support(Ops.GT, "{0} > {1}");
    support(Ops.GOE, "{0} >= {1}");
    support(Ops.BETWEEN, "{0} >= {1} and {0} <= {2}");
    support(Ops.CONTAINS_KEY, "{0} contains key {1}");
    support(Ops.CONTAINS_VALUE, "{0} contains {1}");
    support(Ops.AggOps.COUNT_ALL_AGG, "count(*)");
    support(Ops.AggOps.COUNT_AGG, "count({0})");
    support(Ops.AggOps.MIN_AGG, "min({0})");
    support(Ops.AggOps.MAX_AGG, "max({0})");
    support(Ops.AggOps.SUM_AGG, "sum({0})");
    support(Ops.AggOps.AVG_AGG, "avg({0})");
  }

  protected final void support(Operator operator, String pattern) {
    add(operator, pattern);
    supported.add(operator);
  }

  public boolean isSupported(Operator operator) {
    return supported.contains(operator);
  }
}
