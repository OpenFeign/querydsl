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
package io.github.openfeign.querydsl.sql.json;

import static io.github.openfeign.querydsl.sql.json.QJsonRecord.jsonRecord;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonSchemaPullTest {

  @TempDir File folder;

  @Test
  void extensionMapsJsonColumns() {
    var module = new SQLCodegenModule();
    new SqlJsonCodegenExtension().addSupport(module);

    var mappings = module.get(SchemaTypeMappings.class);
    assertThat(mappings.get("JSONB"))
        .extracting(SchemaTypeMappings.Mapping::expression)
        .isEqualTo("JsonColumnTypes.jsonb()");
    assertThat(mappings.get("json"))
        .extracting(SchemaTypeMappings.Mapping::expression)
        .isEqualTo("JsonColumnTypes.json()");
  }

  @Test
  @Tag("com.querydsl.core.testutil.PostgreSQL")
  void pullsJsonColumnsFromPostgreSQL() throws Exception {
    try (var connection =
        DriverManager.getConnection(
            AbstractJsonQueryTest.url("postgresql", "jdbc:postgresql://localhost:5432/querydsl"),
            "querydsl",
            "querydsl")) {
      assertThat(pullDeclaration(connection, DdlDialect.POSTGRESQL, "public"))
          .contains(
              "public final JsonPath data = column(\"data\", JsonColumnTypes.jsonb(), c ->"
                  + " c.notNull());")
          .contains("public final JsonPath raw = column(\"raw\", JsonColumnTypes.json());");
    }
  }

  @Test
  @Tag("com.querydsl.core.testutil.MySQL")
  void pullsJsonColumnsFromMySQL() throws Exception {
    try (var connection =
        DriverManager.getConnection(
            AbstractJsonQueryTest.url("mysql", "jdbc:mysql://localhost:3306/querydsl"),
            "querydsl",
            "querydsl")) {
      assertThat(pullDeclaration(connection, DdlDialect.MYSQL, null))
          .contains("public final JsonPath raw = column(\"raw\", JsonColumnTypes.json());");
    }
  }

  private String pullDeclaration(Connection connection, DdlDialect dialect, String schemaPattern)
      throws Exception {
    var ddl = DdlGenerator.of(dialect);
    try (var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(jsonRecord)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(jsonRecord)) {
        statement.execute(sql);
      }
      try {
        var config = new MetadataExporterConfigImpl();
        config.setPackageName("test.dsl");
        config.setTargetFolder(folder);
        config.setSchemaDsl(true);
        config.setSchemaPattern(schemaPattern);
        config.setTableNamePattern("ddl_json_record");
        new MetaDataExporter(config).export(connection.getMetaData());
        return Files.readString(new File(folder, "test/dsl/QDdlJsonRecord.java").toPath());
      } finally {
        for (String sql : ddl.dropStatements(jsonRecord)) {
          statement.execute(sql);
        }
      }
    }
  }
}
