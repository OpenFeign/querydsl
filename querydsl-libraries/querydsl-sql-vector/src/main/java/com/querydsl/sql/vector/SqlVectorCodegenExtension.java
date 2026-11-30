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

import com.querydsl.codegen.AbstractModule;
import com.querydsl.codegen.Extension;
import com.querydsl.codegen.utils.model.ClassType;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.codegen.SQLCodegenModule;
import com.querydsl.sql.codegen.SchemaTypeMappings;
import com.querydsl.sql.codegen.TableMetadataReader;
import com.querydsl.vector.VectorPath;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code SqlVectorCodegenExtension} maps vector columns to {@code float[]} in SQL code generation
 */
public final class SqlVectorCodegenExtension implements Extension {

  @Override
  public void addSupport(AbstractModule module) {
    module.get(Configuration.class).registerType("vector", float[].class);
    if (module instanceof SQLCodegenModule) {
      module
          .get(SchemaTypeMappings.class)
          .register(
              "vector",
              new ClassType(VectorPath.class),
              "com.querydsl.sql.vector.VectorColumnTypes",
              "VectorColumnTypes.vector({size})");
      @SuppressWarnings("unchecked")
      List<TableMetadataReader> readers =
          new ArrayList<>(module.get(List.class, SQLCodegenModule.TABLE_METADATA_READERS));
      if (readers.stream().noneMatch(VectorDimensionReader.class::isInstance)) {
        readers.add(new VectorDimensionReader());
        module.bind(SQLCodegenModule.TABLE_METADATA_READERS, readers);
      }
    }
  }
}
