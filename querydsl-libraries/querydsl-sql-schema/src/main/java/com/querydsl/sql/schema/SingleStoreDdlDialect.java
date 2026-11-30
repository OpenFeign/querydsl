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

import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SingleStoreTemplates;

class SingleStoreDdlDialect extends MySQLDdlDialect {

  @Override
  public String getName() {
    return "SINGLESTORE";
  }

  @Override
  public SQLTemplates getDefaultTemplates() {
    return SingleStoreTemplates.DEFAULT;
  }

  @Override
  public String renderDefaultExpression(String sql) {
    return sql;
  }

  @Override
  public boolean supportsForeignKeys() {
    return false;
  }

  @Override
  public boolean supportsCheckConstraints() {
    return false;
  }
}
