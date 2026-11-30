/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.json;

import static fluentq.sql.json.JsonDialects.buildWithOnlyJsonExtension;
import static org.assertj.core.api.Assertions.assertThat;

import fluentq.sql.Configuration;
import fluentq.sql.H2Templates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLTemplates;
import fluentq.sql.codegen.MetaDataExporter;
import fluentq.sql.codegen.MetadataExporterConfigImpl;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JsonCodegenTest {

  @Test
  @Tag("fluentq.core.testutil.H2")
  void exportsH2JsonColumnAsJsonPath() throws Exception {
    try (var connection = H2JsonQueryTest.openH2Connection()) {
      AbstractJsonQueryTest.recreateTable(connection, "bigint", "json");
      export(connection, buildWithOnlyJsonExtension(H2Templates.builder()), "JSON_DOCUMENT", "h2");
    }

    assertGeneratedAndCompiles("h2", "QJsonDocument");
  }

  @Test
  @Tag("fluentq.core.testutil.PostgreSQL")
  void exportsPostgreSQLJsonbColumnAsJsonPath() throws Exception {
    try (var connection = PostgreSQLJsonbQueryTest.openPostgreSQLConnection()) {
      AbstractJsonQueryTest.recreateTable(connection, "bigint", "jsonb");
      export(
          connection,
          buildWithOnlyJsonExtension(PostgreSQLTemplates.builder()),
          "json_document",
          "postgresql");
    }

    assertGeneratedAndCompiles("postgresql", "QJsonDocument");
  }

  private static void export(
      Connection connection, SQLTemplates templates, String table, String folder) throws Exception {
    try {
      var config = new MetadataExporterConfigImpl();
      config.setPackageName("test");
      config.setTargetFolder(new File("target/jsonExport/" + folder));
      config.setTableNamePattern(table);
      var exporter = new MetaDataExporter(config);
      exporter.setConfiguration(new Configuration(templates));
      exporter.export(connection.getMetaData());
    } finally {
      try (var statement = connection.createStatement()) {
        statement.execute("drop table json_document");
      }
    }
  }

  private static void assertGeneratedAndCompiles(String folder, String className) throws Exception {
    var source = Path.of("target/jsonExport", folder, "test", className + ".java");
    assertThat(Files.readString(source))
        .contains("public final JsonPath data = new JsonPath(forProperty(\"data\"));");

    var compilerExitCode =
        ToolProvider.getSystemJavaCompiler()
            .run(
                null,
                null,
                null,
                "-proc:none",
                "-classpath",
                System.getProperty("java.class.path"),
                "-d",
                "target/jsonExport-classes/" + folder,
                source.toString());
    assertThat(compilerExitCode).isZero();
  }
}
