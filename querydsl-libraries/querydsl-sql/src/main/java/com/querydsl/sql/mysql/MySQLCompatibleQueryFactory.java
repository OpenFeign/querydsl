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
package com.querydsl.sql.mysql;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.dml.SQLInsertClause;
import java.sql.Connection;

/**
 * {@code MySQLCompatibleQueryFactory} adds the MySQL insert variants to query factories of
 * databases that support them
 */
public interface MySQLCompatibleQueryFactory {

  SQLInsertClause insert(RelationalPath<?> path);

  Connection getConnection();

  Configuration getConfiguration();

  /**
   * Create a INSERT IGNORE INTO clause
   *
   * @param entity table to insert to
   * @return insert clause
   */
  default SQLInsertClause insertIgnore(RelationalPath<?> entity) {
    var insert = insert(entity);
    insert.addFlag(Position.START_OVERRIDE, "insert ignore into ");
    return insert;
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
  default SQLInsertClause insertOnDuplicateKeyUpdate(RelationalPath<?> entity, String clause) {
    var insert = insert(entity);
    insert.addFlag(Position.END, " on duplicate key update " + clause);
    return insert;
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clause clause
   * @return insert clause
   */
  default SQLInsertClause insertOnDuplicateKeyUpdate(
      RelationalPath<?> entity, Expression<?> clause) {
    var insert = insert(entity);
    insert.addFlag(
        Position.END,
        ExpressionUtils.template(String.class, " on duplicate key update {0}", clause));
    return insert;
  }

  /**
   * Create a INSERT ... ON DUPLICATE KEY UPDATE clause
   *
   * @param entity table to insert to
   * @param clauses clauses
   * @return insert clause
   */
  default SQLInsertClause insertOnDuplicateKeyUpdate(
      RelationalPath<?> entity, Expression<?>... clauses) {
    var insert = insert(entity);
    var flag = new StringBuilder(" on duplicate key update ");
    for (var i = 0; i < clauses.length; i++) {
      flag.append(i > 0 ? ", " : "").append("{").append(i).append("}");
    }
    insert.addFlag(
        Position.END, ExpressionUtils.template(String.class, flag.toString(), (Object[]) clauses));
    return insert;
  }

  default MySQLReplaceClause replace(RelationalPath<?> entity) {
    return new MySQLReplaceClause(getConnection(), getConfiguration(), entity);
  }
}
