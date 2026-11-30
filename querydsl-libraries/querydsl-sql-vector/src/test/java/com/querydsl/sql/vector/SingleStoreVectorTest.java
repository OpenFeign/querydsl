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
package com.querydsl.sql.vector;

import com.querydsl.vector.VectorOps;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Tag;

@Tag("com.querydsl.core.testutil.SingleStore")
class SingleStoreVectorTest extends AbstractSQLVectorTest {

  @Override
  protected Connection connect() throws SQLException {
    try (var connection =
            DriverManager.getConnection("jdbc:singlestore://localhost:3308/", "root", "querydsl");
        var statement = connection.createStatement()) {
      statement.execute("create database if not exists querydsl");
    }
    return DriverManager.getConnection(
        "jdbc:singlestore://localhost:3308/querydsl", "root", "querydsl");
  }

  @Override
  protected SingleStoreVectorTemplates createTemplates() {
    return new SingleStoreVectorTemplates();
  }

  @Override
  protected void recreateVectorDocumentTable(Connection connection) throws SQLException {
    try (var statement = connection.createStatement()) {
      statement.execute("drop table if exists vector_document");
      statement.execute(
          "create table vector_document (id bigint primary key, title varchar(100), embedding"
              + " vector(3))");
    }
  }

  @Override
  protected Set<VectorOps> unsupportedOperators() {
    return EnumSet.of(VectorOps.L1_DISTANCE);
  }
}
