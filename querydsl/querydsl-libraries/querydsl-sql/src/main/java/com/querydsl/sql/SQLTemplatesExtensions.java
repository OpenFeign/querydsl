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
final class SQLTemplatesExtensions {

  private SQLTemplatesExtensions() {}

  private static final class Discovered {

    private static final List<SQLTemplatesExtension> EXTENSIONS = load();

    private static List<SQLTemplatesExtension> load() {
      List<SQLTemplatesExtension> extensions = new ArrayList<>();
      ServiceLoader.load(SQLTemplatesExtension.class, SQLTemplatesExtension.class.getClassLoader())
          .forEach(extensions::add);
      extensions.sort(Comparator.comparing(extension -> extension.getClass().getName()));
      return List.copyOf(extensions);
    }
  }

  static List<SQLTemplatesExtension> discovered() {
    return Discovered.EXTENSIONS;
  }

  static Contributions resolve(
      Class<? extends SQLTemplates> dialect,
      List<SQLTemplatesExtension> discovered,
      List<SQLTemplatesExtension> explicit) {
    var merged = new Contributions();
    Map<Object, Owner> owners = new HashMap<>();
    for (SQLTemplatesExtension extension : discovered) {
      if (explicit.stream().noneMatch(e -> e.getClass().equals(extension.getClass()))) {
        merge(merged, owners, new Owner(extension, false), dialect);
      }
    }
    for (SQLTemplatesExtension extension : explicit) {
      merge(merged, owners, new Owner(extension, true), dialect);
    }
    return merged;
  }

  private static void merge(
      Contributions merged,
      Map<Object, Owner> owners,
      Owner owner,
      Class<? extends SQLTemplates> dialect) {
    var contribution = lookup(owner.extension(), dialect);
    if (contribution == null) {
      return;
    }
    var collected = new Contributions();
    contribution.accept(collected);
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
    collected.columnTypes.forEach(
        (javaClass, columnType) -> {
          claim(owners, List.of(ColumnType.class, javaClass), owner, dialect);
          merged.columnTypes.put(javaClass, columnType);
        });
    collected.tableOverrides.forEach(
        (from, to) -> {
          claim(owners, from, owner, dialect);
          merged.tableOverrides.put(from, to);
        });
  }

  private static void claim(
      Map<Object, Owner> owners, Object key, Owner owner, Class<? extends SQLTemplates> dialect) {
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

  private static Consumer<Contribution> lookup(
      SQLTemplatesExtension extension, Class<? extends SQLTemplates> dialect) {
    Map<Class<?>, Consumer<Contribution>> registrations = new HashMap<>();
    extension.register(
        new Registry() {
          @Override
          public Registry dialect(
              Class<? extends SQLTemplates> registered, Consumer<Contribution> contribution) {
            registrations.put(registered, contribution);
            return this;
          }

          @Override
          public Registry unsupported(Class<? extends SQLTemplates> registered) {
            registrations.put(registered, null);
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

  private record Owner(SQLTemplatesExtension extension, boolean explicit) {}

  static final class Contributions implements Contribution {

    final Map<Operator, String> patterns = new LinkedHashMap<>();

    final Map<Class<?>, Type<?>> customTypes = new LinkedHashMap<>();

    final Map<Class<?>, ColumnType> columnTypes = new LinkedHashMap<>();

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
    public Contribution addColumnType(
        Type<?> type, Predicate<Path<?>> columns, Operator... operators) {
      columnTypes.put(type.getReturnedClass(), new ColumnType(type, columns, Set.of(operators)));
      return this;
    }

    @Override
    public Contribution addTableOverride(SchemaAndTable from, SchemaAndTable to) {
      tableOverrides.put(from, to);
      return this;
    }
  }
}
