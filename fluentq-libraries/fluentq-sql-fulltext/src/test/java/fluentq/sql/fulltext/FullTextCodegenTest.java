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
package fluentq.sql.fulltext;

import static org.assertj.core.api.Assertions.assertThat;

import fluentq.sql.Configuration;
import fluentq.sql.SQLTemplates;
import fluentq.sql.codegen.MetaDataExporter;
import fluentq.sql.codegen.MetadataExporterConfigImpl;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FullTextCodegenTest {

  @FunctionalInterface
  private interface TableSetup {
    void recreate(Statement statement) throws SQLException;
  }

  @Test
  @Tag("fluentq.core.testutil.PostgreSQL")
  void exportsTsVectorColumnsAsTsVectorPath() throws Exception {
    var source =
        exportArticle(
            "postgresql",
            PostgreSQLFullTextTest.openConnection(),
            FullTextDialects.buildPostgreSQLFullTextTemplates(),
            PostgreSQLFullTextTest::recreateArticleTableWithSearchVector);

    assertThat(source)
        .contains(
            "public final TsVectorPath searchVector = new"
                + " TsVectorPath(forProperty(\"searchVector\"));")
        .doesNotContain("FullTextIndex")
        .doesNotContain("FullTextStringPath");
  }

  @Test
  @Tag("fluentq.core.testutil.MySQL")
  void exportsOneFieldPerMySQLFullTextIndex() throws Exception {
    assertMatchIndexFields(
        exportArticle(
            "mysql",
            new MySQLFullTextTest().connect(),
            FullTextDialects.buildMySQLFullTextTemplates(),
            AbstractMatchAgainstTest::recreateArticleTableWithFullTextIndexes));
  }

  @Test
  @Tag("fluentq.core.testutil.MariaDB")
  void exportsOneFieldPerMariaDBFullTextIndex() throws Exception {
    assertMatchIndexFields(
        exportArticle(
            "mariadb",
            new MariaDBFullTextTest().connect(),
            FullTextDialects.buildMariaDBFullTextTemplates(),
            AbstractMatchAgainstTest::recreateArticleTableWithFullTextIndexes));
  }

  @Test
  @Tag("fluentq.core.testutil.SQLServer")
  void exportsSQLServerFullTextColumnsAndIndex() throws Exception {
    var source =
        exportArticle(
            "sqlserver",
            SQLServerFullTextTest.openConnection(),
            FullTextDialects.buildSQLServerFullTextTemplates(),
            SQLServerFullTextTest::recreateArticleTableWithFullTextIndex);

    assertThat(source)
        .contains(
            "public final FullTextStringPath title = new"
                + " FullTextStringPath(forProperty(\"title\"));")
        .contains(
            "public final FullTextStringPath body = new FullTextStringPath(forProperty(\"body\"));")
        .contains(
            "public final SQLServerFullTextIndex fullTextIndex = new"
                + " SQLServerFullTextIndex(this, title, body);");
  }

  @Test
  @Tag("fluentq.core.testutil.SQLite")
  void exportsFts5ColumnsAndTable() throws Exception {
    var source =
        exportArticle(
            "sqlite",
            new SQLiteFullTextTest().connect(),
            FullTextDialects.buildSQLiteFullTextTemplates(),
            SQLiteFullTextTest::recreateFts5ArticleTable);

    assertThat(source)
        .contains(
            "public final FullTextStringPath title = new"
                + " FullTextStringPath(forProperty(\"title\"));")
        .contains(
            "public final FullTextStringPath body = new FullTextStringPath(forProperty(\"body\"));")
        .doesNotContain("FullTextStringPath id")
        .contains("public final Fts5Table fts5 = new Fts5Table(this);");
  }

  private static void assertMatchIndexFields(String source) {
    assertThat(source)
        .contains("public final FullTextIndex ftTitleBody = new FullTextIndex(title, body);")
        .contains("public final FullTextIndex ftBody = new FullTextIndex(body);")
        .contains("public final StringPath title = createString(\"title\");");
  }

  private static String exportArticle(
      String database, Connection connection, SQLTemplates templates, TableSetup setup)
      throws Exception {
    var sourceFolder = "target/fulltextExport-" + database;
    try (connection;
        var statement = connection.createStatement()) {
      setup.recreate(statement);
      var config = new MetadataExporterConfigImpl();
      config.setPackageName("test");
      config.setTargetFolder(new File(sourceFolder));
      config.setTableNamePattern("fulltext_article");
      var exporter = new MetaDataExporter(config);
      exporter.setConfiguration(new Configuration(templates));

      exporter.export(connection.getMetaData());
      statement.execute("drop table fulltext_article");
    }

    var sourceFile = sourceFolder + "/test/QFulltextArticle.java";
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
                sourceFolder + "-classes",
                sourceFile);
    assertThat(compilerExitCode).isZero();
    return Files.readString(Path.of(sourceFile));
  }
}
