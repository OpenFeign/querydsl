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

import com.querydsl.codegen.utils.SimpleCompiler;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.schema.QueryTypeSchemaReader;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

final class SchemaDslExport {

  static final String PACKAGE = "test.dsl";

  private SchemaDslExport() {}

  static Map<String, String> export(
      Connection connection, File folder, String schemaPattern, String tablePattern)
      throws SQLException, IOException {
    var config = new MetadataExporterConfigImpl();
    config.setPackageName(PACKAGE);
    config.setTargetFolder(folder);
    config.setSchemaDsl(true);
    config.setSchemaPattern(schemaPattern);
    config.setTableNamePattern(tablePattern);
    new MetaDataExporter(config).export(connection.getMetaData());
    Map<String, String> sources = new TreeMap<>();
    try (Stream<Path> files = Files.walk(folder.toPath())) {
      for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
        sources.put(file.getFileName().toString(), Files.readString(file));
      }
    }
    return sources;
  }

  static List<RelationalPath<?>> compileAndLoad(File folder) throws Exception {
    List<String> files = new ArrayList<>();
    try (Stream<Path> paths = Files.walk(folder.toPath())) {
      for (Path file : paths.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
        files.add(file.toString());
      }
    }
    assertThat(new SimpleCompiler().run(null, System.out, System.err, files.toArray(new String[0])))
        .isZero();
    var loader = new URLClassLoader(new URL[] {folder.toURI().toURL()});
    List<RelationalPath<?>> tables = new ArrayList<>();
    for (String file : files) {
      var className = PACKAGE + "." + Path.of(file).getFileName().toString().replace(".java", "");
      tables.add(QueryTypeSchemaReader.instance(Class.forName(className, true, loader)));
    }
    return tables;
  }
}
