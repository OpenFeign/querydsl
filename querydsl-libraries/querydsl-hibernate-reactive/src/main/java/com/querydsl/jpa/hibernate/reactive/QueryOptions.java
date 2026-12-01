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
package com.querydsl.jpa.hibernate.reactive;

import com.querydsl.core.types.Path;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.FlushMode;
import org.hibernate.LockMode;
import org.hibernate.reactive.mutiny.Mutiny;
import org.jetbrains.annotations.Nullable;

final class QueryOptions {

  @Nullable Boolean cacheable, readOnly;
  @Nullable String cacheRegion, comment;

  @Nullable FlushMode flushMode;

  final Map<Path<?>, LockMode> lockModes = new HashMap<>();

  QueryOptions copy() {
    var copy = new QueryOptions();
    copy.copyFrom(this);
    return copy;
  }

  void copyFrom(QueryOptions source) {
    cacheable = source.cacheable;
    readOnly = source.readOnly;
    cacheRegion = source.cacheRegion;
    comment = source.comment;
    flushMode = source.flushMode;
    lockModes.putAll(source.lockModes);
  }

  <Q extends Mutiny.SelectionQuery<?>> Q applyTo(Q query) {
    if (cacheable != null) {
      query.setCacheable(cacheable);
    }
    if (cacheRegion != null) {
      query.setCacheRegion(cacheRegion);
    }
    if (comment != null) {
      query.setComment(comment);
    }
    if (readOnly != null) {
      query.setReadOnly(readOnly);
    }
    if (flushMode != null) {
      query.setFlushMode(flushMode);
    }
    lockModes.forEach((path, lockMode) -> query.setLockMode(path.toString(), lockMode));
    return query;
  }
}
