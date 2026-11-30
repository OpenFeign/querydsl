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

import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.RelationalPathBase;
import java.sql.Types;

public class QLegacyAccount extends RelationalPathBase<QLegacyAccount> {

  public static final QLegacyAccount legacyAccount = new QLegacyAccount("legacyAccount");

  public final NumberPath<Long> accountId = createNumber("accountId", Long.class);

  public final StringPath owner = createString("owner");

  public final PrimaryKey<QLegacyAccount> primary = createPrimaryKey(accountId);

  public QLegacyAccount(String variable) {
    super(QLegacyAccount.class, variable, null, "DDL_LEGACY_ACCOUNT");
    addMetadata(
        accountId, ColumnMetadata.named("ACCOUNT_ID").ofType(Types.BIGINT).withIndex(1).notNull());
    addMetadata(
        owner, ColumnMetadata.named("OWNER").ofType(Types.VARCHAR).withIndex(2).withSize(60));
  }
}
