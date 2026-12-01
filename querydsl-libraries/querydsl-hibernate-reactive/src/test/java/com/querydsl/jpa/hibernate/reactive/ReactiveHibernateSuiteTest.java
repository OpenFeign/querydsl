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

import com.querydsl.jpa.AbstractJPATest;
import com.querydsl.jpa.JPAProviderExtension;
import com.querydsl.jpa.TargetExtension;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

@Tag("com.querydsl.core.testutil.PostgreSQL")
@ExtendWith({TargetExtension.class, JPAProviderExtension.class})
class ReactiveHibernateSuiteTest extends AbstractJPATest {

  @RegisterExtension
  static final ReactiveDatabaseExtension database = new ReactiveDatabaseExtension();

  @Override
  protected BlockingReactiveQuery<?> query() {
    return new BlockingReactiveQuery<Void>(database.getBoundSession());
  }

  @Override
  protected BlockingReactiveQuery<?> testQuery() {
    return new BlockingReactiveQuery<Void>(database.getBoundSession());
  }

  @Override
  protected void save(Object entity) {
    var boundSession = database.getBoundSession();
    var session = boundSession.session();
    boundSession.runOnContextAndAwait(() -> session.persist(entity).call(session::flush));
  }
}
