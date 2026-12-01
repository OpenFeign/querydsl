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

import org.hibernate.FlushMode;
import org.jetbrains.annotations.ApiStatus;

/**
 * Query options shared by the blocking and the reactive Hibernate queries
 *
 * @param <Q> concrete query type
 */
@Deprecated
public interface HibernateOptionsQuery<Q extends HibernateOptionsQuery<Q>> {

  @ApiStatus.Internal
  HibernateQueryOptions getHibernateOptions();

  @SuppressWarnings("unchecked")
  private Q self() {
    return (Q) this;
  }

  /** Enable caching of this query result set. */
  default Q setCacheable(boolean cacheable) {
    getHibernateOptions().cacheable = cacheable;
    return self();
  }

  /** Set the name of the query cache region, or {@code null} for the default query cache. */
  default Q setCacheRegion(String cacheRegion) {
    getHibernateOptions().cacheRegion = cacheRegion;
    return self();
  }

  /** Add a comment to the generated SQL. */
  default Q setComment(String comment) {
    getHibernateOptions().comment = comment;
    return self();
  }

  /** Override the current session flush mode, just for this query. */
  default Q setFlushMode(FlushMode flushMode) {
    getHibernateOptions().flushMode = flushMode;
    return self();
  }

  /** Load the entities of this query read-only, so Hibernate never dirty-checks them. */
  default Q setReadOnly(boolean readOnly) {
    getHibernateOptions().readOnly = readOnly;
    return self();
  }
}
