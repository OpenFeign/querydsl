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
package com.querydsl.sql.codegen;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.schema.DdlDialect;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.Tag;

@Tag("com.querydsl.core.testutil.DB2")
class DB2SchemaDslRoundTripTest extends AbstractSchemaDslRoundTripTest {

  @Override
  protected Connection connect() throws SQLException {
    return DriverManager.getConnection("jdbc:db2://localhost:50000/sample", "db2inst1", "a3sd!fDj");
  }

  @Override
  protected DdlDialect getDialect() {
    return DdlDialect.DB2;
  }

  @Override
  protected String getSchemaPattern() {
    return "DB2INST1";
  }

  @Override
  protected String getTablePattern() {
    return "RT_%";
  }

  @Override
  protected void verifyPulledDeclarations(Map<String, String> pulled) {
    assertThat(pulled.get("QRtCustomer.java")).contains("bigint(\"ID\", c -> c.identity()");
    assertThat(pulled.get("QRtOrder.java"))
        .contains("fk -> fk.onDelete(ForeignKeyAction.CASCADE)")
        .contains("checkSql(\"CK_RT_ORDER_PRIORITY\", ");
  }
}
