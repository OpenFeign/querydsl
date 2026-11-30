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
import com.querydsl.sql.types.Type;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Contributes operator patterns, types and table overrides to the dialects it registers and their
 * subclasses. Applied when the templates reach a {@link Configuration}, not before.
 */
@Deprecated
public interface SQLTemplatesExtension {

  void register(Registry registry);

  interface Registry {

    Registry registerDialect(
        Class<? extends SQLTemplates> dialect, Consumer<Contribution> contribution);

    Registry excludeDialect(Class<? extends SQLTemplates> dialect);
  }

  interface Contribution {

    Contribution add(Operator operator, String pattern);

    Contribution add(Map<Operator, String> patterns);

    Contribution addCustomType(Type<?> type);

    /** Binds {@code type} for the matching columns and for constants of {@code operators}. */
    Contribution bindTypeToColumns(
        Type<?> type, Predicate<Path<?>> columnFilter, Operator... operators);

    Contribution addTableOverride(SchemaAndTable from, SchemaAndTable to);
  }
}
