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
package com.querydsl.sql.schema;

import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import java.util.Collection;
import java.util.List;

/**
 * Renders DDL for tables in one dialect. Identifiers, schema printing and name overrides follow the
 * {@link Configuration}, so the DDL names what the queries of that configuration use.
 */
public final class DdlGenerator {

  private final DdlRenderer renderer;

  private DdlGenerator(DdlDialect dialect, Configuration configuration) {
    this.renderer = new DdlRenderer(dialect, configuration);
  }

  public static DdlGenerator of(DdlDialect dialect) {
    return new DdlGenerator(dialect, new Configuration(dialect.getDefaultTemplates()));
  }

  public static DdlGenerator of(DdlDialect dialect, Configuration configuration) {
    return new DdlGenerator(dialect, configuration);
  }

  public List<String> createStatements(RelationalPath<?>... tables) {
    return createStatements(QueryTypeSchemaReader.read(tables));
  }

  public List<String> createStatements(Collection<? extends RelationalPath<?>> tables) {
    return createStatements(QueryTypeSchemaReader.read(tables));
  }

  public List<String> createStatements(ResolvedSchema schema) {
    return renderer.renderCreateStatements(schema);
  }

  public List<String> dropStatements(RelationalPath<?>... tables) {
    return dropStatements(QueryTypeSchemaReader.read(tables));
  }

  public List<String> dropStatements(Collection<? extends RelationalPath<?>> tables) {
    return dropStatements(QueryTypeSchemaReader.read(tables));
  }

  public List<String> dropStatements(ResolvedSchema schema) {
    return renderer.renderDropStatements(schema);
  }

  /** The create statements, each terminated by {@code delimiter} and a line break. */
  public String createScript(ResolvedSchema schema, String delimiter) {
    var script = new StringBuilder();
    for (String statement : createStatements(schema)) {
      script.append(statement).append(delimiter).append('\n');
    }
    return script.toString();
  }
}
