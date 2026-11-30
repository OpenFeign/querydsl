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
import static com.querydsl.sql.schema.QOrder.order;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.types.ConstructorExpression;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.schema.QOrder.OrderRow;
import org.junit.jupiter.api.Test;

class TableQueryTest {

  private final Configuration configuration = new Configuration(PostgreSQLTemplates.DEFAULT);

  @Test
  void joinsThroughDeclaredForeignKey() {
    var query =
        new SQLQuery<Void>(configuration)
            .select(order.id, customer.name)
            .from(order)
            .join(customer)
            .on(order.customerFk.on(customer))
            .where(order.status.eq("PAID"));

    assertThat(query.getSQL().getSQL())
        .isEqualTo(
            """
            select o.id, c.name
            from ddl_orders o
            join ddl_customer c
            on o.customer_id = c.id
            where o.status = ?""");
  }

  @Test
  void rowTypeProjectsThroughRecordConstructor() {
    assertThat(order.getProjection()).isInstanceOf(ConstructorExpression.class);
    assertThat(order.getProjection().getType()).isEqualTo(OrderRow.class);
    assertThat(order.getProjection().getArgs())
        .containsExactly(order.id, order.customerId, order.status, order.total, order.createdAt);
  }
}
