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
package com.querydsl.jpa.hibernate;

import jakarta.persistence.QueryFlushMode;
import org.hibernate.FlushMode;
import org.hibernate.query.SelectionQuery;
import org.jetbrains.annotations.Nullable;

/** Options of {@link HibernateOptionsQuery}, shared by the blocking and the reactive queries */
@Deprecated
public final class HibernateQueryOptions {

  @Nullable Boolean cacheable, readOnly;
  @Nullable String cacheRegion, comment;
  @Nullable FlushMode flushMode;

  public HibernateQueryOptions copy() {
    var copy = new HibernateQueryOptions();
    copy.copyFrom(this);
    return copy;
  }

  public void copyFrom(HibernateQueryOptions source) {
    cacheable = source.cacheable;
    readOnly = source.readOnly;
    cacheRegion = source.cacheRegion;
    comment = source.comment;
    flushMode = source.flushMode;
  }

  @Nullable
  public Boolean getCacheable() {
    return cacheable;
  }

  @Nullable
  public Boolean getReadOnly() {
    return readOnly;
  }

  @Nullable
  public String getCacheRegion() {
    return cacheRegion;
  }

  @Nullable
  public String getComment() {
    return comment;
  }

  @Nullable
  public QueryFlushMode getQueryFlushMode() {
    if (flushMode == null) {
      return null;
    }
    return switch (flushMode) {
      case ALWAYS -> QueryFlushMode.FLUSH;
      case MANUAL, COMMIT -> QueryFlushMode.NO_FLUSH;
      case AUTO -> QueryFlushMode.DEFAULT;
    };
  }

  void applyTo(SelectionQuery<?> query) {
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
      query.setQueryFlushMode(getQueryFlushMode());
    }
  }
}
