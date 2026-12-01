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
package fluentq.jpa.hibernate.reactive;

import fluentq.core.types.Path;
import fluentq.jpa.hibernate.HibernateQueryOptions;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.LockMode;
import org.hibernate.reactive.mutiny.Mutiny;

final class QueryOptions {

  final HibernateQueryOptions hibernateOptions = new HibernateQueryOptions();

  final Map<Path<?>, LockMode> lockModes = new HashMap<>();

  QueryOptions copy() {
    var copy = new QueryOptions();
    copy.copyFrom(this);
    return copy;
  }

  void copyFrom(QueryOptions source) {
    hibernateOptions.copyFrom(source.hibernateOptions);
    lockModes.putAll(source.lockModes);
  }

  <Q extends Mutiny.SelectionQuery<?>> Q applyTo(Q query) {
    if (hibernateOptions.getCacheable() != null) {
      query.setCacheable(hibernateOptions.getCacheable());
    }
    if (hibernateOptions.getCacheRegion() != null) {
      query.setCacheRegion(hibernateOptions.getCacheRegion());
    }
    if (hibernateOptions.getComment() != null) {
      query.setComment(hibernateOptions.getComment());
    }
    if (hibernateOptions.getReadOnly() != null) {
      query.setReadOnly(hibernateOptions.getReadOnly());
    }
    if (hibernateOptions.getQueryFlushMode() != null) {
      query.setFlushMode(hibernateOptions.getQueryFlushMode());
    }
    lockModes.forEach((path, lockMode) -> query.setLockMode(path.toString(), lockMode));
    return query;
  }
}
