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

import com.querydsl.core.types.Predicate;
import java.util.ArrayList;
import java.util.List;

/** The {@code IF} clause of a lightweight transaction. */
record CqlIfClause(Kind kind, List<Predicate> conditions) {

  enum Kind {
    EXISTS,
    NOT_EXISTS,
    CONDITIONS
  }

  static final CqlIfClause EXISTS = new CqlIfClause(Kind.EXISTS, List.of());

  static final CqlIfClause NOT_EXISTS = new CqlIfClause(Kind.NOT_EXISTS, List.of());

  static CqlIfClause conditions(List<Predicate> conditions) {
    return new CqlIfClause(Kind.CONDITIONS, List.copyOf(conditions));
  }

  CqlIfClause and(List<Predicate> added) {
    var all = new ArrayList<>(conditions);
    all.addAll(added);
    return conditions(all);
  }
}
