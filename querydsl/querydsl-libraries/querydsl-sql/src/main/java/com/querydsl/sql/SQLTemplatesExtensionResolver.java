/*
 * Copyright 2015, The Querydsl Team (http://www.com.querydsl.com/team)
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
package com.querydsl.sql;

import com.querydsl.core.types.Operator;
import com.querydsl.core.types.Path;
import com.querydsl.sql.SQLTemplatesExtension.Contribution;
import com.querydsl.sql.SQLTemplatesExtension.Registry;
import com.querydsl.sql.types.Type;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

@Deprecated
final class SQLTemplatesExtensionResolver {

  private SQLTemplatesExtensionResolver() {}

  private static final class DiscoveredExtensionsHolder {

    private static final List<SQLTemplatesExtension> EXTENSIONS =
        loadServiceExtensionsSortedByClassName();

    private static List<SQLTemplatesExtension> loadServiceExtensionsSortedByClassName() {
      List<SQLTemplatesExtension> extensions = new ArrayList<>();
      ServiceLoader.load(SQLTemplatesExtension.class, SQLTemplatesExtension.class.getClassLoader())
          .forEach(extensions::add);
      extensions.sort(Comparator.comparing(extension -> extension.getClass().getName()));
      return List.copyOf(extensions);
    }
  }

  static List<SQLTemplatesExtension> getDiscoveredExtensions() {
    return DiscoveredExtensionsHolder.EXTENSIONS;
  }

  static CollectedContributions collectContributions(
      Class<? extends SQLTemplates> dialect,
      List<SQLTemplatesExtension> discoveredExtensions,
      List<SQLTemplatesExtension> explicitExtensions) {
    var merged = new CollectedContributions();
    Map<Object, ContributionOwner> owners = new HashMap<>();
    for (SQLTemplatesExtension extension : discoveredExtensions) {
      if (explicitExtensions.stream().noneMatch(e -> e.getClass().equals(extension.getClass()))) {
        mergeExtensionContribution(
            merged, owners, new ContributionOwner(extension, false), dialect);
      }
    }
    for (SQLTemplatesExtension extension : explicitExtensions) {
      mergeExtensionContribution(merged, owners, new ContributionOwner(extension, true), dialect);
    }
    return merged;
  }

  private static void mergeExtensionContribution(
      CollectedContributions merged,
      Map<Object, ContributionOwner> owners,
      ContributionOwner owner,
      Class<? extends SQLTemplates> dialect) {
    var contributionCallback = findContributionForDialect(owner.extension(), dialect);
    if (contributionCallback == null) {
      return;
    }
    var collected = new CollectedContributions();
    contributionCallback.accept(collected);
    collected.patterns.forEach(
        (operator, pattern) -> {
          claim(owners, operator, owner, dialect);
          merged.patterns.put(operator, pattern);
        });
    collected.customTypes.forEach(
        (javaClass, type) -> {
          claim(owners, javaClass, owner, dialect);
          merged.customTypes.put(javaClass, type);
        });
    collected.columnTypeBindings.forEach(
        (javaClass, binding) -> {
          claim(owners, List.of(ColumnTypeBinding.class, javaClass), owner, dialect);
          merged.columnTypeBindings.put(javaClass, binding);
        });
    collected.tableOverrides.forEach(
        (from, to) -> {
          claim(owners, from, owner, dialect);
          merged.tableOverrides.put(from, to);
        });
  }

  private static void claim(
      Map<Object, ContributionOwner> owners,
      Object key,
      ContributionOwner owner,
      Class<? extends SQLTemplates> dialect) {
    var previous = owners.put(key, owner);
    if (previous != null && previous.explicit() == owner.explicit()) {
      throw new IllegalStateException(
          "SQL templates extensions %s and %s both contribute %s for %s"
              .formatted(
                  previous.extension().getClass().getName(),
                  owner.extension().getClass().getName(),
                  key,
                  dialect.getName()));
    }
  }

  private static Consumer<Contribution> findContributionForDialect(
      SQLTemplatesExtension extension, Class<? extends SQLTemplates> dialect) {
    Map<Class<?>, Consumer<Contribution>> registrations = new HashMap<>();
    extension.register(
        new Registry() {
          @Override
          public Registry registerDialect(
              Class<? extends SQLTemplates> dialect, Consumer<Contribution> contribution) {
            registrations.put(dialect, contribution);
            return this;
          }

          @Override
          public Registry excludeDialect(Class<? extends SQLTemplates> dialect) {
            registrations.put(dialect, null);
            return this;
          }
        });
    for (Class<?> type = dialect; type != null; type = type.getSuperclass()) {
      if (registrations.containsKey(type)) {
        return registrations.get(type);
      }
    }
    return null;
  }

  private record ContributionOwner(SQLTemplatesExtension extension, boolean explicit) {}

  static final class CollectedContributions implements Contribution {

    final Map<Operator, String> patterns = new LinkedHashMap<>();

    final Map<Class<?>, Type<?>> customTypes = new LinkedHashMap<>();

    final Map<Class<?>, ColumnTypeBinding> columnTypeBindings = new LinkedHashMap<>();

    final Map<SchemaAndTable, SchemaAndTable> tableOverrides = new LinkedHashMap<>();

    @Override
    public Contribution add(Operator operator, String pattern) {
      patterns.put(operator, pattern);
      return this;
    }

    @Override
    public Contribution add(Map<Operator, String> patterns) {
      this.patterns.putAll(patterns);
      return this;
    }

    @Override
    public Contribution addCustomType(Type<?> type) {
      customTypes.put(type.getReturnedClass(), type);
      return this;
    }

    @Override
    public Contribution bindTypeToColumns(
        Type<?> type, Predicate<Path<?>> columnFilter, Operator... operators) {
      columnTypeBindings.put(
          type.getReturnedClass(), new ColumnTypeBinding(type, columnFilter, Set.of(operators)));
      return this;
    }

    @Override
    public Contribution addTableOverride(SchemaAndTable from, SchemaAndTable to) {
      tableOverrides.put(from, to);
      return this;
    }
  }
}
