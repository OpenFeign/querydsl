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
package fluentq.sql;

import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class SQLDialects {

  private SQLDialects() {}

  public static List<SQLTemplates.Builder> createAllDialectBuilders() {
    return List.of(
        CUBRIDTemplates.builder(),
        CockroachDBTemplates.builder(),
        DB2Templates.builder(),
        DerbyTemplates.builder(),
        DuckDBTemplates.builder(),
        FirebirdTemplates.builder(),
        H2Templates.builder(),
        HSQLDBTemplates.builder(),
        MariaDBTemplates.builder(),
        MySQLTemplates.builder(),
        OracleTemplates.builder(),
        PostgreSQLTemplates.builder(),
        SQLServer2005Templates.builder(),
        SQLServer2008Templates.builder(),
        SQLServer2012Templates.builder(),
        SQLServerTemplates.builder(),
        SQLiteTemplates.builder(),
        SingleStoreTemplates.builder(),
        TeradataTemplates.builder(),
        TursoTemplates.builder());
  }

  public static List<String> findRegisteredServiceClassNames(Class<?> service) {
    return ServiceLoader.load(service).stream()
        .map(provider -> provider.type().getName())
        .collect(Collectors.toList());
  }

  public static Set<Class<?>> findDialectsContributedBy(
      SQLTemplatesExtension extension, Predicate<SQLTemplates> hasContribution) {
    return createAllDialectBuilders().stream()
        .map(builder -> builder.withoutDiscoveredExtensions().withExtensions(extension).build())
        .filter(templates -> hasContribution.test(new Configuration(templates).getTemplates()))
        .map(Object::getClass)
        .collect(Collectors.toSet());
  }
}
