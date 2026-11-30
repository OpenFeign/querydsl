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
package com.querydsl.sql.spatial;

import static com.querydsl.sql.spatial.QPlace.place;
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

class SpatialSchemaPullTest {

  @TempDir File folder;

  @Test
  void extensionMapsGeometryColumns() {
    var module = new SQLCodegenModule();
    new SpatialSupport().addSupport(module);

    assertThat(module.get(SchemaTypeMappings.class).get("POINT"))
        .extracting(SchemaTypeMappings.Mapping::expression)
        .isEqualTo("SpatialColumnTypes.point(0)");
  }

  @Test
  @Tag("com.querydsl.core.testutil.PostgreSQL")
  void pullsGeometryColumnsFromPostGIS() throws Exception {
    var ddl = DdlGenerator.of(DdlDialect.POSTGRESQL);
    try (var connection =
            DriverManager.getConnection(
                AbstractSpatialSchemaDatabaseTest.resolveUrl(
                    "postgresql", "jdbc:postgresql://localhost:5432/querydsl"),
                "querydsl",
                "querydsl");
        var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(place)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(place)) {
        statement.execute(sql);
      }
      try {
        var config = new MetadataExporterConfigImpl();
        config.setPackageName("test.dsl");
        config.setTargetFolder(folder);
        config.setSchemaDsl(true);
        config.setSchemaPattern("public");
        config.setTableNamePattern("ddl_place");
        new MetaDataExporter(config).export(connection.getMetaData());

        assertThat(Files.readString(new File(folder, "test/dsl/QDdlPlace.java").toPath()))
            .contains("import com.querydsl.sql.spatial.SpatialColumnTypes;")
            .contains(
                "public final GeometryPath<Geometry> location = column(\"location\","
                    + " SpatialColumnTypes.geometry(0), c -> c.notNull());");
      } finally {
        for (String sql : ddl.dropStatements(place)) {
          statement.execute(sql);
        }
      }
    }
  }
}
