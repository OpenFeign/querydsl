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

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;

public class QRoundTripCustomer extends Table<Tuple> {

  public static final QRoundTripCustomer roundTripCustomer = new QRoundTripCustomer("c");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());

  public final StringPath name = varchar("name", 100, c -> c.notNull());

  public final StringPath email = varchar("email", 200, c -> c.unique());

  public final PrimaryKey<Tuple> pk = primaryKey("pk_rt_customer", id);

  public QRoundTripCustomer(String variable) {
    super(Tuple.class, variable, null, "rt_customer");
  }
}
