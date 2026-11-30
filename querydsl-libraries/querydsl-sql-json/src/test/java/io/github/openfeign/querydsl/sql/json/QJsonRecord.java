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
package io.github.openfeign.querydsl.sql.json;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;

public class QJsonRecord extends Table<Tuple> {

  public static final QJsonRecord jsonRecord = new QJsonRecord("r");

  public final NumberPath<Long> id = bigint("id");

  public final JsonPath data = column("data", JsonColumnTypes.jsonb(), c -> c.notNull());

  public final JsonPath raw = column("raw", JsonColumnTypes.json());

  public final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_json_record", id);

  public QJsonRecord(String variable) {
    super(Tuple.class, variable, null, "ddl_json_record");
  }
}
