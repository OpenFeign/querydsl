/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.sql.mysql;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.dml.FlaggedClause;

/**
 * {@code MySQLCompatibleQueryFactory} adds the MySQL insert variants to query factories of
 * databases that support them, for JDBC and R2DBC
 *
 * @param <I> insert clause type
 */
@Deprecated
public interface MySQLCompatibleQueryFactory<I extends FlaggedClause<I>> {

  I insert(RelationalPath<?> path);

  /**
   * Create a INSERT IGNORE INTO clause
   *
   * @param entity table to insert to
   * @return insert clause
   */
  default I insertIgnore(RelationalPath<?> entity) {
    return insert(entity).addFlag(Position.START_OVERRIDE, "insert ignore into ");
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * <p>The clause is inlined into the statement without escaping. Use {@link
   * #insertOnDuplicateKeyUpdate(RelationalPath, Expression[])} for values that are not constant.
   *
   * @param entity table to insert to
   * @param clause clause
   * @return insert clause
   */
  default I insertOnDuplicateKeyUpdate(RelationalPath<?> entity, String clause) {
    return insert(entity).addFlag(Position.END, " on duplicate key update " + clause);
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clause clause
   * @return insert clause
   */
  default I insertOnDuplicateKeyUpdate(RelationalPath<?> entity, Expression<?> clause) {
    return insert(entity)
        .addFlag(
            Position.END,
            ExpressionUtils.template(String.class, " on duplicate key update {0}", clause));
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clauses clauses
   * @return insert clause
   */
  default I insertOnDuplicateKeyUpdate(RelationalPath<?> entity, Expression<?>... clauses) {
    var flag = new StringBuilder(" on duplicate key update ");
    for (var i = 0; i < clauses.length; i++) {
      flag.append(i > 0 ? ", " : "").append("{").append(i).append("}");
    }
    return insert(entity)
        .addFlag(Position.END, ExpressionUtils.template(String.class, flag.toString(), clauses));
  }
}
