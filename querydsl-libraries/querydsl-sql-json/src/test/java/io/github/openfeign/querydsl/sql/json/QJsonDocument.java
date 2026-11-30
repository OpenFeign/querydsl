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

import static com.querydsl.core.types.PathMetadataFactory.forVariable;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.RelationalPathBase;
import java.sql.Types;

public class QJsonDocument extends RelationalPathBase<Tuple> {

  private static final long serialVersionUID = 4271863524806170355L;

  public static final QJsonDocument jsonDocument = new QJsonDocument("doc");

  public final NumberPath<Long> id = createNumber("id", Long.class);

  public final StringPath title = createString("title");

  public final JsonPath data = new JsonPath(forProperty("data"));

  public QJsonDocument(String variable) {
    super(Tuple.class, forVariable(variable), null, "json_document");
    addMetadata(id, ColumnMetadata.named("id").ofType(Types.BIGINT));
    addMetadata(title, ColumnMetadata.named("title").ofType(Types.VARCHAR));
    addMetadata(data, ColumnMetadata.named("data").ofType(Types.OTHER));
  }
}
