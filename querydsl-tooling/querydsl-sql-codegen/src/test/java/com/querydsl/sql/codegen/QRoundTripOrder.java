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
package com.querydsl.sql.codegen;

import static com.querydsl.sql.schema.ForeignKeyAction.CASCADE;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class QRoundTripOrder extends Table<Tuple> {

  public static final QRoundTripOrder roundTripOrder = new QRoundTripOrder("o");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());

  public final NumberPath<Long> customerId = bigint("customer_id", c -> c.notNull());

  public final NumberPath<Integer> priority = integer("priority", c -> c.notNull().defaultValue(0));

  public final NumberPath<BigDecimal> total = decimal("total", 12, 2);

  public final DateTimePath<LocalDateTime> createdAt = timestamp("created_at");

  public final PrimaryKey<Tuple> pk = primaryKey("pk_rt_order", id);

  public final ForeignKey<Tuple> customerFk =
      foreignKey(
          "fk_rt_order_customer",
          customerId,
          QRoundTripCustomer.class,
          "id",
          fk -> fk.onDelete(CASCADE));

  public QRoundTripOrder(String variable) {
    super(Tuple.class, variable, null, "rt_order");
    index("ix_rt_order_customer", customerId, createdAt);
    check("ck_rt_order_priority", priority.goe(0));
  }
}
