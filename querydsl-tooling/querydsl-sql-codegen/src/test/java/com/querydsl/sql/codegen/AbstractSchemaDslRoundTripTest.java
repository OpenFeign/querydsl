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

import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

abstract class AbstractSchemaDslRoundTripTest {

  private static final List<RelationalPath<?>> FIXTURE =
      List.of(QRoundTripCustomer.roundTripCustomer, QRoundTripOrder.roundTripOrder);

  @TempDir File first;

  @TempDir File second;

  protected abstract Connection connect() throws SQLException;

  protected abstract DdlDialect getDialect();

  @Nullable
  protected abstract String getSchemaPattern();

  protected String getTablePattern() {
    return "rt_%";
  }

  protected void verifyPulledDeclarations(Map<String, String> pulled) {
    assertThat(pulled.get("QRtCustomer.java"))
        .contains("public final NumberPath<Long> id = bigint(\"id\", c -> c.identity());")
        .contains("public final StringPath name = varchar(\"name\", 100, c -> c.notNull());");
    assertThat(pulled.get("QRtOrder.java"))
        .contains(
            "public final NumberPath<Long> customerId = bigint(\"customer_id\", c ->"
                + " c.notNull().propertyName(\"customerId\"));")
        .contains("fk -> fk.onDelete(ForeignKeyAction.CASCADE)")
        .contains("index(\"ix_rt_order_customer\", customerId, createdAt);")
        .contains("checkSql(\"ck_rt_order_priority\", ");
  }

  @Test
  void pulledDeclarationsRecreateTheSameSchema() throws Exception {
    var ddl = DdlGenerator.of(getDialect());
    try (var connection = connect()) {
      for (String sql : ddl.dropStatements(FIXTURE)) {
        try (var statement = connection.createStatement()) {
          statement.execute(sql);
        } catch (SQLException e) {
          assertThat(sql).startsWith("drop table");
        }
      }
      executeDdlStatements(connection, ddl.createStatements(FIXTURE));
      try {
        var pulled =
            SchemaDslExport.export(connection, first, getSchemaPattern(), getTablePattern());
        var tables = SchemaDslExport.compileAndLoad(first);
        verifyPulledDeclarations(pulled);

        executeDdlStatements(connection, ddl.dropStatements(FIXTURE));
        executeDdlStatements(connection, ddl.createStatements(tables));

        assertThat(
                SchemaDslExport.export(connection, second, getSchemaPattern(), getTablePattern()))
            .isEqualTo(pulled);
      } finally {
        executeDdlStatements(connection, ddl.dropStatements(FIXTURE));
      }
    }
  }

  private static void executeDdlStatements(Connection connection, List<String> statements)
      throws SQLException {
    try (var statement = connection.createStatement()) {
      for (String sql : statements) {
        statement.execute(sql);
      }
    }
  }
}
