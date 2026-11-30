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
package com.querydsl.core.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ResultSetAdapterTest {

  private static final OffsetDateTime TYPED =
      OffsetDateTime.of(2026, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC);

  private static final Timestamp UNTYPED = Timestamp.valueOf("2026-01-02 03:04:05");

  private final ResultSetAdapter adapter = new ResultSetAdapter(resultSet());

  @Test
  void getObjectByIndexPassesTypeToDriver() throws SQLException {
    assertThat(adapter.getObject(1, OffsetDateTime.class)).isEqualTo(TYPED);
  }

  @Test
  void getObjectByLabelPassesTypeToDriver() throws SQLException {
    assertThat(adapter.getObject("created", OffsetDateTime.class)).isEqualTo(TYPED);
  }

  private static ResultSet resultSet() {
    return (ResultSet)
        Proxy.newProxyInstance(
            ResultSet.class.getClassLoader(),
            new Class<?>[] {ResultSet.class},
            (proxy, method, args) -> {
              if (method.getName().equals("getObject")) {
                return args.length == 2 && args[1] == OffsetDateTime.class ? TYPED : UNTYPED;
              }
              throw new UnsupportedOperationException(method.getName());
            });
  }
}
