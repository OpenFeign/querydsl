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

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.ForeignKey;

public class QPayment extends Table<Tuple> {

  public final NumberPath<Long> id = bigint("id", c -> c.notNull());

  public final NumberPath<Long> accountRef =
      bigint("account_ref", c -> c.propertyName("accountRef"));

  public final ForeignKey<QLegacyAccount> accountFk =
      foreignKey("fk_ddl_payment_account", accountRef, QLegacyAccount.class, "accountId");

  public QPayment(String variable) {
    super(Tuple.class, variable, null, "ddl_payment");
    primaryKey(null, id);
  }
}
