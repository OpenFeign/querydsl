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

import com.fasterxml.jackson.databind.JsonNode;
import com.querydsl.codegen.AbstractModule;
import com.querydsl.codegen.CodegenModule;
import com.querydsl.codegen.Extension;
import com.querydsl.codegen.TypeMappings;
import com.querydsl.codegen.utils.model.ClassType;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.codegen.SQLCodegenModule;
import com.querydsl.sql.codegen.SchemaTypeMappings;
import java.util.HashSet;
import java.util.Set;

/** {@code SqlJsonCodegenExtension} maps json and jsonb columns to {@link JsonPath} */
public final class SqlJsonCodegenExtension implements Extension {

  @Override
  public void addSupport(AbstractModule module) {
    Configuration configuration;
    try {
      configuration = module.get(Configuration.class);
    } catch (IllegalArgumentException e) {
      return;
    }
    configuration.registerType("json", JsonNode.class);
    configuration.registerType("jsonb", JsonNode.class);
    module
        .get(TypeMappings.class)
        .register(new ClassType(JsonNode.class), new ClassType(JsonPath.class));

    @SuppressWarnings("unchecked")
    Set<String> imports = new HashSet<>(module.get(Set.class, CodegenModule.IMPORTS));
    imports.add(JsonPath.class.getPackageName());
    module.bind(CodegenModule.IMPORTS, imports);

    if (module instanceof SQLCodegenModule) {
      var schemaTypes = module.get(SchemaTypeMappings.class);
      var jsonPath = new ClassType(JsonPath.class);
      var columnTypes = "io.github.openfeign.querydsl.sql.json.JsonColumnTypes";
      schemaTypes.register("json", jsonPath, columnTypes, "JsonColumnTypes.json()");
      schemaTypes.register("jsonb", jsonPath, columnTypes, "JsonColumnTypes.jsonb()");
    }
  }
}
