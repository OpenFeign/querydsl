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
package com.querydsl.sql.singlestore;

import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLQueryFactory;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SingleStoreTemplates;
import com.querydsl.sql.mysql.MySQLCompatibleQueryFactory;
import java.sql.Connection;
import java.util.function.Supplier;

/** SingleStore specific implementation of SQLQueryFactory */
@Deprecated
public class SingleStoreQueryFactory extends SQLQueryFactory
    implements MySQLCompatibleQueryFactory {

  public SingleStoreQueryFactory(Configuration configuration, Supplier<Connection> connection) {
    super(configuration, connection);
  }

  public SingleStoreQueryFactory(Supplier<Connection> connection) {
    this(new Configuration(new SingleStoreTemplates()), connection);
  }

  public SingleStoreQueryFactory(SQLTemplates templates, Supplier<Connection> connection) {
    this(new Configuration(templates), connection);
  }
}
