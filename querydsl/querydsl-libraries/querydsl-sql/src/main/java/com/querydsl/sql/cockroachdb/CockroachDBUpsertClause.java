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
package com.querydsl.sql.cockroachdb;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.dml.SQLInsertClause;
import java.sql.Connection;
import java.util.function.Supplier;

/**
 * {@code CockroachDBUpsertClause} is an UPSERT INTO clause
 *
 * <p>UPSERT works like INSERT, except that a row whose primary key already exists is overwritten
 * with the given column values instead of raising a conflict.
 */
@Deprecated
public class CockroachDBUpsertClause extends SQLInsertClause {

  protected static final String UPSERT_INTO = "upsert into ";

  public CockroachDBUpsertClause(
      Connection connection, SQLTemplates templates, RelationalPath<?> entity) {
    super(connection, templates, entity);
    addFlag(Position.START_OVERRIDE, UPSERT_INTO);
  }

  public CockroachDBUpsertClause(
      Connection connection, Configuration configuration, RelationalPath<?> entity) {
    super(connection, configuration, entity);
    addFlag(Position.START_OVERRIDE, UPSERT_INTO);
  }

  public CockroachDBUpsertClause(
      Supplier<Connection> connection, Configuration configuration, RelationalPath<?> entity) {
    super(connection, configuration, entity);
    addFlag(Position.START_OVERRIDE, UPSERT_INTO);
  }
}
