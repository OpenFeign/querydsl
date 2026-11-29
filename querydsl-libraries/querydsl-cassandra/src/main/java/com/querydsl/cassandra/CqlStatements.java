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

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.DriverException;
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import com.querydsl.core.QueryException;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.Operation;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.Nullable;

final class CqlStatements {

  private CqlStatements() {}

  static SimpleStatement toStatement(CqlSerializer serializer) {
    var values = serializer.getConstants().stream().map(CqlRows::bind).toArray();
    return SimpleStatement.newInstance(serializer.toString(), values);
  }

  static ResultSet execute(
      @Nullable CqlSession session,
      UnaryOperator<SimpleStatement> customizer,
      SimpleStatement statement) {
    if (session == null) {
      throw new IllegalStateException("Created without a CqlSession");
    }
    try {
      return session.execute(customizer.apply(statement));
    } catch (DriverException e) {
      throw new QueryException(
          "Cassandra rejected [%s]: %s".formatted(statement.getQuery(), e.getMessage()), e);
    }
  }

  static void requirePartitionKey(
      CqlEntityPathBase<?> entity, @Nullable Predicate where, String statement) {
    var restricted = new HashSet<Path<?>>();
    collectKeyRestrictions(where, restricted);
    for (Path<?> key : entity.getPartitionKey()) {
      if (!restricted.contains(key)) {
        throw new IllegalStateException(
            "%s on %s must restrict every partition key column with eq or in, missing %s"
                .formatted(statement, entity.getTableName(), key));
      }
    }
  }

  static void rejectPrimaryKeyColumns(CqlEntityPathBase<?> entity, Collection<Path<?>> paths) {
    for (Path<?> path : paths) {
      if (entity.getColumnMetadata(path).map(CqlColumnMetadata::isPrimaryKey).orElse(false)) {
        throw new IllegalArgumentException("Primary key column %s cannot be set".formatted(path));
      }
    }
  }

  private static void collectKeyRestrictions(@Nullable Expression<?> predicate, Set<Path<?>> keys) {
    if (predicate instanceof Operation<?> operation) {
      var operator = operation.getOperator();
      if (operator == Ops.AND) {
        operation.getArgs().forEach(arg -> collectKeyRestrictions(arg, keys));
      } else if ((operator == Ops.EQ || operator == Ops.IN)
          && operation.getArg(0) instanceof Path<?> path) {
        keys.add(path);
      }
    }
  }
}
