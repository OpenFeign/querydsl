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

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import java.util.List;

final class FullTextColumns {

  private FullTextColumns() {}

  static Expression<Object> of(List<? extends Path<?>> columns) {
    return ExpressionUtils.list(Object.class, requireNonEmpty(columns));
  }

  static <C extends List<? extends Path<?>>> C requireNonEmpty(C columns) {
    if (columns.isEmpty()) {
      throw new IllegalArgumentException("At least one full-text indexed column is required");
    }
    return columns;
  }
}
