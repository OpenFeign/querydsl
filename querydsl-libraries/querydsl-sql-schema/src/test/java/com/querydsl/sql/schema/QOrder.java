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

import static com.querydsl.sql.schema.ForeignKeyAction.CASCADE;

import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.QCustomer.CustomerRow;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class QOrder extends Table<QOrder.OrderRow> {

  public record OrderRow(
      Long id, Long customerId, String status, BigDecimal total, LocalDateTime createdAt) {}

  public static final QOrder order = new QOrder("o");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());

  public final NumberPath<Long> customerId =
      bigint("customer_id", c -> c.notNull().property("customerId"));

  public final StringPath status = varchar("status", 20, c -> c.notNull().defaultValue("NEW"));

  public final NumberPath<BigDecimal> total = decimal("total", 12, 2, c -> c.notNull());

  public final DateTimePath<LocalDateTime> createdAt =
      timestamp(
          "created_at",
          c ->
              c.notNull()
                  .property("createdAt")
                  .defaultExpression(DateTimeExpression.currentTimestamp()));

  public final PrimaryKey<OrderRow> pk = primaryKey("pk_ddl_orders", id);

  public final ForeignKey<CustomerRow> customerFk;

  public QOrder(String variable) {
    this(variable, true);
  }

  public QOrder(String variable, boolean cascade) {
    this(variable, cascade, true);
  }

  public QOrder(String variable, boolean cascade, boolean check) {
    super(OrderRow.class, variable, "public", "ddl_orders");
    customerFk =
        cascade
            ? foreignKey(
                "fk_ddl_orders_customer",
                customerId,
                QCustomer.class,
                "id",
                fk -> fk.onDelete(CASCADE))
            : foreignKey("fk_ddl_orders_customer", customerId, QCustomer.class, "id");
    index("ix_ddl_orders_customer", customerId, createdAt);
    if (check) {
      check("ck_ddl_orders_total", total.goe(BigDecimal.ZERO));
    }
  }
}
