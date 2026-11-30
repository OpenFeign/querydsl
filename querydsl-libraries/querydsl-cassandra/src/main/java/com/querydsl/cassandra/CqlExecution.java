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
import com.datastax.oss.driver.api.core.data.CqlVector;
import com.querydsl.core.QueryException;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

final class CqlExecution {

  private CqlExecution() {}

  static SimpleStatement toStatement(CqlSerializer serializer) {
    var bindableValues =
        serializer.getConstants().stream().map(CqlExecution::toBindableValue).toArray();
    return SimpleStatement.newInstance(serializer.toString(), bindableValues);
  }

  private static Object toBindableValue(Object constant) {
    if (constant instanceof Enum<?> e) {
      return e.name();
    }
    if (constant instanceof float[] vector) {
      var components = new Float[vector.length];
      for (var i = 0; i < vector.length; i++) {
        components[i] = vector[i];
      }
      return CqlVector.newInstance(components);
    }
    return constant;
  }

  static ResultSet executeCustomized(
      @Nullable CqlSession session,
      Function<SimpleStatement, SimpleStatement> statementCustomizer,
      SimpleStatement statement) {
    if (session == null) {
      throw new IllegalStateException("Created without a CqlSession");
    }
    try {
      return session.execute(statementCustomizer.apply(statement));
    } catch (DriverException e) {
      throw new QueryException(
          "Cassandra rejected [%s]: %s".formatted(statement.getQuery(), e.getMessage()), e);
    }
  }
}
