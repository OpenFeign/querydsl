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

import static com.querydsl.sql.vector.QDocument.document;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.Configuration;
import com.querydsl.sql.SQLQueryFactory;
import com.querydsl.sql.codegen.MetaDataExporter;
import com.querydsl.sql.codegen.MetadataExporterConfigImpl;
import com.querydsl.vector.VectorOps;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.MySQL")
class MySQLVectorTest extends AbstractSQLVectorTest {

  private Connection connection;

  @Override
  protected Connection connect() throws SQLException {
    connection =
        DriverManager.getConnection("jdbc:mysql://localhost:3309/querydsl", "querydsl", "querydsl");
    return connection;
  }

  @Override
  protected MySQLVectorTemplates createTemplates() {
    return new MySQLVectorTemplates();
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
    return EnumSet.complementOf(EnumSet.of(VectorOps.DIMENSION_COUNT));
  }

  @Test
  void insertAndSelectEmbeddingWithInlinedLiterals() {
    var literalsConfiguration = new Configuration(createTemplates());
    literalsConfiguration.setUseLiterals(true);
    var literalsQueryFactory = new SQLQueryFactory(literalsConfiguration, () -> connection);
    literalsQueryFactory
        .insert(document)
        .columns(document.id, document.title, document.embedding)
        .values(5L, "literal", new float[] {3, -4, 0.5f})
        .execute();
    try {
      var embedding =
          literalsQueryFactory
              .select(document.embedding)
              .from(document)
              .where(document.id.eq(5L))
              .fetchOne();

      assertThat(embedding).containsExactly(3f, -4f, 0.5f);
    } finally {
      literalsQueryFactory.delete(document).where(document.id.eq(5L)).execute();
    }
  }

  @Test
  void exportsVectorColumnAsVectorPath() throws Exception {
    var config = new MetadataExporterConfigImpl();
    config.setPackageName("test");
    config.setTargetFolder(new File("target/mysqlVectorExport"));
    config.setTableNamePattern("vector_document");
    var exporter = new MetaDataExporter(config);
    exporter.setConfiguration(new Configuration(createTemplates()));

    exporter.export(connection.getMetaData());

    assertThat(Files.readString(Path.of("target/mysqlVectorExport/test/QVectorDocument.java")))
        .contains(
            "public final VectorPath embedding = new VectorPath(forProperty(\"embedding\"));");
  }
}
