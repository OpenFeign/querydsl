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

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.Configuration;
import com.querydsl.sql.codegen.MetaDataExporter;
import com.querydsl.sql.codegen.MetadataExporterConfigImpl;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.PostgreSQL")
class TsVectorCodegenTest {

  @Test
  void exportsTsVectorColumnsAsTsVectorPath() throws Exception {
    try (var connection = PostgreSQLFullTextTest.openConnection();
        var statement = connection.createStatement()) {
      PostgreSQLFullTextTest.recreateArticleTableWithSearchVector(statement);
      var config = new MetadataExporterConfigImpl();
      config.setPackageName("test");
      config.setTargetFolder(new File("target/fulltextExport"));
      config.setTableNamePattern("fulltext_article");
      var exporter = new MetaDataExporter(config);
      exporter.setConfiguration(new Configuration(new PostgreSQLFullTextTemplates()));

      exporter.export(connection.getMetaData());
      statement.execute("drop table fulltext_article");
    }

    var generatedSource =
        Files.readString(Path.of("target/fulltextExport/test/QFulltextArticle.java"));
    assertThat(generatedSource)
        .contains(
            "public final TsVectorPath searchVector = new"
                + " TsVectorPath(forProperty(\"searchVector\"));");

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
                "target/fulltextExport-classes",
                "target/fulltextExport/test/QFulltextArticle.java");
    assertThat(compilerExitCode).isZero();
  }
}
