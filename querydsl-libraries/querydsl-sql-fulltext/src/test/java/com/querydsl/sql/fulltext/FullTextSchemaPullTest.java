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
package com.querydsl.sql.fulltext;

import static com.querydsl.sql.fulltext.QSearchDocument.searchDocument;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.codegen.MetaDataExporter;
import com.querydsl.sql.codegen.MetadataExporterConfigImpl;
import com.querydsl.sql.codegen.SQLCodegenModule;
import com.querydsl.sql.codegen.SchemaTypeMappings;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import java.io.File;
import java.nio.file.Files;
import java.sql.DriverManager;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FullTextSchemaPullTest {

  @TempDir File folder;

  @Test
  void extensionMapsTsvectorColumns() {
    var module = new SQLCodegenModule();
    new SqlFullTextCodegenExtension().addSupport(module);

    assertThat(module.get(SchemaTypeMappings.class).get("tsvector"))
        .extracting(SchemaTypeMappings.Mapping::expression)
        .isEqualTo("FullTextColumnTypes.tsvector()");
  }

  @Test
  @Tag("com.querydsl.core.testutil.PostgreSQL")
  void pullsTsvectorColumnFromPostgreSQL() throws Exception {
    var ddl = DdlGenerator.of(DdlDialect.POSTGRESQL);
    try (var connection =
            DriverManager.getConnection(
                "jdbc:postgresql://localhost:5433/querydsl", "querydsl", "querydsl");
        var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(searchDocument)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(searchDocument)) {
        statement.execute(sql);
      }
      try {
        var config = new MetadataExporterConfigImpl();
        config.setPackageName("test.dsl");
        config.setTargetFolder(folder);
        config.setSchemaDsl(true);
        config.setSchemaPattern("public");
        config.setTableNamePattern("ddl_search_document");
        new MetaDataExporter(config).export(connection.getMetaData());

        assertThat(Files.readString(new File(folder, "test/dsl/QDdlSearchDocument.java").toPath()))
            .contains("import com.querydsl.sql.fulltext.FullTextColumnTypes;")
            .contains(
                "public final TsVectorPath search = column(\"search\","
                    + " FullTextColumnTypes.tsvector());");
      } finally {
        for (String sql : ddl.dropStatements(searchDocument)) {
          statement.execute(sql);
        }
      }
    }
  }
}
