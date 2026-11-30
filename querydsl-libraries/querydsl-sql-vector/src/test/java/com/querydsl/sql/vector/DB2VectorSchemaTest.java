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

import com.querydsl.sql.schema.DdlDialect;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Locale;
import org.junit.jupiter.api.Tag;

@Tag("com.querydsl.core.testutil.DB2")
class DB2VectorSchemaTest extends AbstractVectorSchemaDatabaseTest {

  @Override
  protected Connection connect() throws SQLException {
    return DriverManager.getConnection("jdbc:db2://localhost:50000/sample", "db2inst1", "a3sd!fDj");
  }

  @Override
  protected DdlDialect getDialect() {
    return DdlDialect.DB2;
  }

  @Override
  protected QEmbedding getTableUnderTest() {
    return QEmbedding.unindexed;
  }

  @Override
  protected String getReportedTypePrefix() {
    return "varchar";
  }

  @Override
  protected String toMetadataIdentifier(String name) {
    return name.toUpperCase(Locale.ROOT);
  }
}
