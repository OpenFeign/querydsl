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

import com.querydsl.codegen.AbstractModule;
import com.querydsl.codegen.CodegenModule;
import com.querydsl.codegen.Extension;
import com.querydsl.codegen.TypeMappings;
import com.querydsl.codegen.utils.model.ClassType;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.codegen.SQLCodegenModule;
import com.querydsl.sql.codegen.SchemaTypeMappings;
import com.querydsl.sql.codegen.TableMetadataReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code SqlFullTextCodegenExtension} maps PostgreSQL {@code tsvector} columns to {@link
 * TsVectorPath} and adds the full-text indexes of MySQL, MariaDB, SQL Server and SQLite FTS5 tables
 * to the query types in SQL code generation
 */
public final class SqlFullTextCodegenExtension implements Extension {

  @SuppressWarnings("unchecked")
  @Override
  public void addSupport(AbstractModule module) {
    if (!(module instanceof SQLCodegenModule)) {
      return;
    }
    module.get(Configuration.class).registerType("tsvector", TsVector.class);
    module
        .get(SchemaTypeMappings.class)
        .register(
            "tsvector",
            new ClassType(TsVectorPath.class),
            "com.querydsl.sql.fulltext.FullTextColumnTypes",
            "FullTextColumnTypes.tsvector()");
    module
        .get(TypeMappings.class)
        .register(new ClassType(TsVector.class), new ClassType(TsVectorPath.class));

    Set<String> imports = new HashSet<>(module.get(Set.class, CodegenModule.IMPORTS));
    imports.add(TsVectorPath.class.getPackageName());
    module.bind(CodegenModule.IMPORTS, imports);

    List<TableMetadataReader> readers =
        new ArrayList<>(module.get(List.class, SQLCodegenModule.TABLE_METADATA_READERS));
    if (readers.stream().noneMatch(FullTextMetadataReader.class::isInstance)) {
      readers.add(new FullTextMetadataReader());
      module.bind(SQLCodegenModule.TABLE_METADATA_READERS, readers);
    }
  }
}
