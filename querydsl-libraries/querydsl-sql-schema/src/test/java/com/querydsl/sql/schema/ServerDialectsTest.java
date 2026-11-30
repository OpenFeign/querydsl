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
package com.querydsl.sql.schema;

import static com.querydsl.sql.schema.QCustomer.customer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ServerDialectsTest {

  @Test
  void rendersSqlServerTypesAndIdentity() {
    assertThat(DdlGenerator.of(DdlDialect.SQLSERVER).createStatements(customer).get(0))
        .contains("id bigint identity(1, 1) not null")
        .contains("nvarchar(100) not null");
    assertThat(DdlDialect.SQLSERVER.renderTypeName(PortableSqlType.TEXT, 0, 0))
        .isEqualTo("nvarchar(max)");
    assertThat(DdlDialect.SQLSERVER.renderTypeName(PortableSqlType.TIMESTAMP_WITH_TIME_ZONE, 0, 0))
        .isEqualTo("datetimeoffset");
    assertThatThrownBy(() -> DdlDialect.SQLSERVER.renderForeignKeyAction(ForeignKeyAction.RESTRICT))
        .isInstanceOf(UnsupportedDdlException.class);
  }
}
