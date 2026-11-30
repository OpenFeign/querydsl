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

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.codegen.MetaDataExporter;
import com.querydsl.sql.codegen.MetadataExporterConfigImpl;
import com.querydsl.sql.codegen.SQLCodegenModule;
import com.querydsl.sql.codegen.SchemaTypeMappings;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VectorSchemaPullTest {

  private static final String DECLARATION =
      "public final VectorPath vector = column(\"vector\", VectorColumnTypes.vector(3), c ->"
          + " c.notNull());";

  @TempDir File folder;

  @Test
  void extensionMapsVectorColumns() {
    var module = new SQLCodegenModule();
    new SqlVectorCodegenExtension().addSupport(module);

    assertThat(module.get(SchemaTypeMappings.class).get("VECTOR"))
        .extracting(SchemaTypeMappings.Mapping::expression)
        .isEqualTo("VectorColumnTypes.vector({size})");
  }

  @Test
  @Tag("com.querydsl.core.testutil.PostgreSQL")
  void pullsVectorColumnFromPostgreSQL() throws Exception {
    try (var connection = PostgreSQLVectorTest.openPgvectorConnection();
        var statement = connection.createStatement()) {
      statement.execute("create extension if not exists vector");
      assertThat(pullDeclaration(connection, DdlDialect.POSTGRESQL, QEmbedding.embedding, "public"))
          .contains("import com.querydsl.sql.vector.VectorColumnTypes;")
          .contains(DECLARATION);
    }
  }

  @Test
  @Tag("com.querydsl.core.testutil.MySQL")
  void pullsVectorColumnFromMySQL() throws Exception {
    try (var connection =
        DriverManager.getConnection(
            "jdbc:mysql://localhost:3309/querydsl", "querydsl", "querydsl")) {
      assertThat(pullDeclaration(connection, DdlDialect.MYSQL, QEmbedding.unindexed, null))
          .contains(DECLARATION);
    }
  }

  @Test
  @Tag("com.querydsl.core.testutil.MariaDB")
  void pullsVectorColumnFromMariaDB() throws Exception {
    try (var connection =
        DriverManager.getConnection(
            "jdbc:mariadb://localhost:3307/querydsl", "querydsl", "querydsl")) {
      assertThat(pullDeclaration(connection, DdlDialect.MARIADB, QEmbedding.embedding, null))
          .contains(DECLARATION);
    }
  }

  private String pullDeclaration(
      Connection connection, DdlDialect dialect, QEmbedding table, String schemaPattern)
      throws Exception {
    var ddl = DdlGenerator.of(dialect);
    executeDdlStatements(connection, ddl.dropStatements(table));
    executeDdlStatements(connection, ddl.createStatements(table));
    try {
      var config = new MetadataExporterConfigImpl();
      config.setPackageName("test.dsl");
      config.setTargetFolder(folder);
      config.setSchemaDsl(true);
      config.setSchemaPattern(schemaPattern);
      config.setTableNamePattern("ddl_embedding");
      new MetaDataExporter(config).export(connection.getMetaData());
      return Files.readString(new File(folder, "test/dsl/QDdlEmbedding.java").toPath());
    } finally {
      executeDdlStatements(connection, ddl.dropStatements(table));
    }
  }

  private static void executeDdlStatements(Connection connection, Iterable<String> statements)
      throws SQLException {
    try (var statement = connection.createStatement()) {
      for (String sql : statements) {
        statement.execute(sql);
      }
    }
  }
}
